/**
 * Copyright 2020 The Department of Interior
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package gov.geoplatform.uasdm.maintenance;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.CollectionStatus;
import gov.geoplatform.uasdm.CollectionStatusQuery;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTaskQuery;
import gov.geoplatform.uasdm.bus.OrthoProcessingTask;
import gov.geoplatform.uasdm.graph.UasComponent;
import gov.geoplatform.uasdm.odm.ODMProcessingTask;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.odm.ODMUploadTask;
import gov.geoplatform.uasdm.service.request.WorkflowService;

/**
 * Fails workflow tasks which have been in progress for too long without an
 * update, and resolves collection statuses which are still in progress but no
 * longer have any tasks behind them.
 */
@Component
public class LingeringWorkflowTaskCleanupJob
{
  private static final Logger logger                      = LoggerFactory.getLogger(LingeringWorkflowTaskCleanupJob.class);

  static final String         TIMEOUT_MESSAGE             = "The task timed out (was processing for too long with no updates). Contact your technical support.";

  /**
   * ODM processing tasks and uploads which are finalizing
   */
  static final int            SHORT_EXPIRE_DAYS           = 1;

  /**
   * ODM upload and ortho processing tasks
   */
  static final int            MEDIUM_EXPIRE_DAYS          = 3;

  /**
   * All other tasks
   */
  static final int            DEFAULT_EXPIRE_DAYS         = 7;

  /**
   * The counts of what one cleanup changed.
   *
   * @param tasksFailed
   *          workflow tasks marked as failed because they timed out
   * @param statusesUpdated
   *          collection statuses recalculated from their tasks
   * @param statusesFailed
   *          collection statuses with no tasks whose component exists, marked
   *          as failed
   * @param statusesDeleted
   *          collection statuses with no tasks whose component no longer
   *          exists, deleted
   */
  public static record Result(int tasksFailed, int statusesUpdated, int statusesFailed, int statusesDeleted)
  {
  }

  private final Clock clock;

  public LingeringWorkflowTaskCleanupJob()
  {
    this(Clock.systemUTC());
  }

  LingeringWorkflowTaskCleanupJob(Clock clock)
  {
    this.clock = clock;
  }

  public static void main(String[] args)
  {
    new LingeringWorkflowTaskCleanupJob().cleanUp();
  }

  /**
   * Runs once a day at 04:00. Cron format: second minute hour day-of-month
   * month day-of-week
   */
  @Scheduled(cron = "0 0 4 * * *")
  public void cleanUp()
  {
    try
    {
      Result result = this.inRequest();

      logger.info("Lingering workflow cleanup: {} tasks failed, {} collection statuses updated, {} failed, {} deleted", result.tasksFailed(), result.statusesUpdated(), result.statusesFailed(), result.statusesDeleted());
    }
    catch (Throwable t)
    {
      logger.error("Unhandled exception thrown during cleanup", t);
    }
  }

  @Request
  private Result inRequest()
  {
    return this.run();
  }

  /**
   * Runs both cleanups. Must be called within a request.
   */
  Result run()
  {
    Result statuses = this.cleanupCollectionStatus();
    int tasksFailed = this.cleanupWorkflowTasks();

    return new Result(tasksFailed, statuses.statusesUpdated(), statuses.statusesFailed(), statuses.statusesDeleted());
  }

  /**
   * @return the number of days without an update after which a task which is
   *         still in progress is considered to have timed out
   */
  static int getExpireDays(AbstractWorkflowTask task)
  {
    if (task instanceof ODMProcessingTask || isFinalizingUpload(task))
    {
      return SHORT_EXPIRE_DAYS;
    }
    else if (task instanceof ODMUploadTask || task instanceof OrthoProcessingTask)
    {
      return MEDIUM_EXPIRE_DAYS;
    }

    return DEFAULT_EXPIRE_DAYS;
  }

  private static boolean isFinalizingUpload(AbstractWorkflowTask task)
  {
    String message = task.getMessage();

    return WorkflowTaskStatus.STARTED.toString().equals(task.getStatus()) && message != null && message.toLowerCase().contains(WorkflowService.FINALIZING_UPLOAD_MESSAGE.toLowerCase());
  }

  /**
   * @return true if the task was last updated more than its expiry period
   *         before now
   */
  boolean isExpired(AbstractWorkflowTask task)
  {
    Date lastUpdate = task.getLastUpdateDate();

    if (lastUpdate == null)
    {
      return false;
    }

    Instant cutoff = this.clock.instant().minus(Duration.ofDays(getExpireDays(task)));

    return lastUpdate.toInstant().isBefore(cutoff);
  }

  /**
   * More than x days old? And still processing? Yeah, no.
   *
   * @return the number of tasks marked as failed
   */
  int cleanupWorkflowTasks()
  {
    int failed = 0;

    AbstractWorkflowTaskQuery query = new AbstractWorkflowTaskQuery(new QueryFactory());
    query.WHERE(query.getStatus().EQ(ODMStatus.RUNNING.getLabel()).OR(query.getStatus().EQ(ODMStatus.QUEUED.getLabel()).OR(query.getStatus().EQ(ODMStatus.NEW.getLabel())).OR(query.getStatus().EQ("Processing")).OR(query.getStatus().EQ(WorkflowTaskStatus.STARTED.toString()))));

    try (OIterator<? extends AbstractWorkflowTask> it = query.getIterator())
    {
      while (it.hasNext())
      {
        AbstractWorkflowTask staleEntity = it.next();

        String taskOid = staleEntity.getOid();

        try
        {
          if (this.isExpired(staleEntity))
          {
            logger.error("Workflow task [" + taskOid + "] has been processing too long without updates [" + getExpireDays(staleEntity) + " days]. Failing task.");

            AbstractWorkflowTask task = AbstractWorkflowTask.lock(taskOid);
            task.setStatus(ODMStatus.FAILED.getLabel());
            task.setMessage(TIMEOUT_MESSAGE);
            task.apply();

            failed++;
          }
        }
        catch (Throwable t)
        {
          logger.error("Unexpected exception encountered while cleaning up workflow tasks on record [" + taskOid + "]", t);
        }
      }
    }

    return failed;
  }

  /**
   * Recalculates each in-progress collection status from its tasks. A status
   * with no tasks is marked as failed, or deleted if its component no longer
   * exists.
   *
   * @return the counts of statuses updated, failed and deleted; the task count
   *         is always 0
   */
  Result cleanupCollectionStatus()
  {
    int updatedCount = 0;
    int failedCount = 0;
    int deletedCount = 0;

    CollectionStatusQuery query = new CollectionStatusQuery(new QueryFactory());
    query.WHERE(query.getStatus().EQ(ODMStatus.RUNNING.getLabel()).OR(query.getStatus().EQ(ODMStatus.QUEUED.getLabel()).OR(query.getStatus().EQ(ODMStatus.NEW.getLabel())).OR(query.getStatus().EQ("Processing"))));

    try (OIterator<? extends CollectionStatus> it = query.getIterator())
    {
      while (it.hasNext())
      {
        CollectionStatus staleEntity = it.next();

        String oid = staleEntity.getOid();
        String componentId = staleEntity.getComponent();
        String productId = staleEntity.getProductId();

        try
        {
          int updated = CollectionStatus.updateStatus(componentId, productId);

          if (updated == 0)
          {
            // No associated tasks... Lingering status object?

            var col = UasComponent.get(componentId);
            CollectionStatus colStat = CollectionStatus.lock(oid);

            if (col == null)
            {
              logger.error("No associated tasks for CollectionStatus object, and referencing collection does not exist! Deleting lingering CollectionStatus [" + colStat.getOid() + "] object.");
              colStat.delete();

              deletedCount++;
            }
            else
            {
              logger.error("No associated tasks for CollectionStatus object [" + col.getS3location() + "]! Updating status of CollectionStatus object [" + colStat.getOid() + "] to Failed.");
              colStat.setStatus(ODMStatus.FAILED.getLabel());
              colStat.apply();

              failedCount++;
            }
          }
          else
          {
            updatedCount++;
          }
        }
        catch (Throwable t)
        {
          logger.error("Unexpected exception encountered while cleaning up collection status on record [" + oid + "]", t);
        }
      }
    }

    return new Result(0, updatedCount, failedCount, deletedCount);
  }
}
