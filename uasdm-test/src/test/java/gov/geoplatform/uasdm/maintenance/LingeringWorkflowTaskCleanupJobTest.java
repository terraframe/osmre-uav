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
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.CollectionStatus;
import gov.geoplatform.uasdm.CollectionStatusQuery;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.OrthoProcessingTask;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.odm.ODMProcessingTask;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.odm.ODMUploadTask;
import gov.geoplatform.uasdm.service.request.WorkflowService;
import gov.geoplatform.uasdm.test.Area51DataSet;

/**
 * Runway sets a task's last update date when it is saved, so instead of
 * back-dating tasks these tests run the job with a clock moved forward.
 *
 * The job processes every in-progress task and status in the database, so the
 * assertions only look at the records each test creates.
 */
public class LingeringWorkflowTaskCleanupJobTest extends Area51DataTest
{
  /**
   * Last modification date given to the collection statuses the tests create
   */
  private static final Date OLD_DATE = Date.from(Instant.parse("2020-01-01T00:00:00Z"));

  /**
   * A clock which can be moved forward between calls, standing in for time
   * passing between scheduled runs of the same job instance.
   */
  private static class AdjustableClock extends Clock
  {
    private Instant instant;

    AdjustableClock(Instant instant)
    {
      this.instant = instant;
    }

    void advance(Duration duration)
    {
      this.instant = this.instant.plus(duration);
    }

    @Override
    public Instant instant()
    {
      return this.instant;
    }

    @Override
    public ZoneId getZone()
    {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone)
    {
      return this;
    }
  }

  private List<String> taskOids;

  private List<String> statusOids;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    this.taskOids = new LinkedList<>();
    this.statusOids = new LinkedList<>();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    if (this.statusOids != null)
    {
      for (String oid : this.statusOids)
      {
        CollectionStatus status = getStatus(oid);

        if (status != null)
        {
          status.delete();
        }
      }
    }

    if (this.taskOids != null)
    {
      for (String oid : this.taskOids)
      {
        AbstractWorkflowTask.get(oid).delete();
      }
    }

    super.tearDown();
  }

  /**
   * A job which sees the time as the given number of days from now.
   */
  private static LingeringWorkflowTaskCleanupJob daysLater(long days)
  {
    return new LingeringWorkflowTaskCleanupJob(Clock.offset(Clock.systemUTC(), Duration.ofDays(days)));
  }

  private static String getCollectionOid()
  {
    return Area51DataSet.COLLECTION_FISHBED.getServerObject().getOid();
  }

  private <T extends WorkflowTask> T createTask(T task, String status, String message)
  {
    task.setGeoprismUser(Area51DataSet.USER_ADMIN.getServerObject());
    task.setComponent(getCollectionOid());
    task.setUploadId("lingering-test-" + UUID.randomUUID());
    task.setTaskLabel("Lingering cleanup test");
    task.setStatus(status);
    task.setMessage(message);
    task.apply();

    this.taskOids.add(task.getOid());

    return task;
  }

  private CollectionStatus createStatus(String componentId, String status)
  {
    CollectionStatus collectionStatus = new CollectionStatus();
    collectionStatus.setComponent(componentId);
    collectionStatus.setStatus(status);
    collectionStatus.setLastModificationDate(OLD_DATE);
    collectionStatus.apply();

    this.statusOids.add(collectionStatus.getOid());

    return collectionStatus;
  }

  private static CollectionStatus getStatus(String oid)
  {
    try
    {
      return CollectionStatus.get(oid);
    }
    catch (com.runwaysdk.dataaccess.cache.DataNotFoundException e)
    {
      return null;
    }
  }

  private static void deleteStatusesForComponent(String componentId)
  {
    CollectionStatusQuery query = new CollectionStatusQuery(new QueryFactory());
    query.WHERE(query.getComponent().EQ(componentId));

    try (OIterator<? extends CollectionStatus> it = query.getIterator())
    {
      for (CollectionStatus status : it.getAll())
      {
        status.delete();
      }
    }
  }

  private static AbstractWorkflowTask reload(AbstractWorkflowTask task)
  {
    return AbstractWorkflowTask.get(task.getOid());
  }

  /*
   * getExpireDays
   */

  @Test
  @Request
  public void testExpireDaysByTaskType()
  {
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.SHORT_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(new ODMProcessingTask()));
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.MEDIUM_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(new ODMUploadTask()));
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.MEDIUM_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(new OrthoProcessingTask()));
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(new WorkflowTask()));
  }

  @Test
  @Request
  public void testExpireDaysFinalizingUpload()
  {
    WorkflowTask task = new WorkflowTask();
    task.setStatus(WorkflowTaskStatus.STARTED.toString());
    task.setMessage("Step 3: " + WorkflowService.FINALIZING_UPLOAD_MESSAGE.toUpperCase());

    // The message is matched without regard to case
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.SHORT_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(task));

    // The finalizing message only shortens the expiry for started tasks
    task.setStatus(ODMStatus.RUNNING.getLabel());

    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(task));
  }

  @Test
  @Request
  public void testExpireDaysStartedWithoutMessage()
  {
    WorkflowTask task = new WorkflowTask();
    task.setStatus(WorkflowTaskStatus.STARTED.toString());

    // Previously threw a NullPointerException
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS, LingeringWorkflowTaskCleanupJob.getExpireDays(task));
  }

  /*
   * isExpired
   */

  @Test
  @Request
  public void testIsExpiredWithoutLastUpdate()
  {
    // An unsaved task has no last update date
    Assert.assertFalse(daysLater(365).isExpired(new WorkflowTask()));
  }

  @Test
  @Request
  public void testIsExpiredAtBoundary()
  {
    WorkflowTask task = this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), null);

    Assert.assertFalse(daysLater(0).isExpired(task));
    Assert.assertFalse(daysLater(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS - 1).isExpired(task));
    Assert.assertTrue(daysLater(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS + 1).isExpired(task));
  }

  @Test
  @Request
  public void testSameInstanceSeesTimePass()
  {
    WorkflowTask task = this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), null);

    // One job instance, as Spring creates for the scheduled runs
    AdjustableClock clock = new AdjustableClock(Instant.now());
    LingeringWorkflowTaskCleanupJob job = new LingeringWorkflowTaskCleanupJob(clock);

    // First run: the task is new
    Assert.assertFalse(job.isExpired(reload(task)));
    job.cleanupWorkflowTasks();
    Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reload(task).getStatus());

    // Time passes before the next run of the same instance
    clock.advance(Duration.ofDays(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS + 1));

    // The next run checks against the new time rather than the time of the
    // first run or of construction
    Assert.assertTrue(job.isExpired(reload(task)));
    job.cleanupWorkflowTasks();
    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(task).getStatus());
  }

  @Test
  public void testSystemClockIsNotFixed() throws InterruptedException
  {
    // The default constructor uses the system clock, which reports the current
    // time on every call rather than the time it was created
    Clock clock = Clock.systemUTC();

    Instant first = clock.instant();
    Thread.sleep(5);
    Instant second = clock.instant();

    Assert.assertTrue(second.isAfter(first));
  }

  /*
   * cleanupWorkflowTasks
   */

  @Test
  @Request
  public void testRecentTaskIsKept()
  {
    WorkflowTask task = this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), "Still going");

    daysLater(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS - 1).cleanupWorkflowTasks();

    AbstractWorkflowTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Still going", reloaded.getMessage());
  }

  @Test
  @Request
  public void testExpiredTaskIsFailed()
  {
    WorkflowTask task = this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), "Still going");

    int failed = daysLater(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS + 1).cleanupWorkflowTasks();

    AbstractWorkflowTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals(LingeringWorkflowTaskCleanupJob.TIMEOUT_MESSAGE, reloaded.getMessage());
    Assert.assertTrue(failed >= 1);
  }

  @Test
  @Request
  public void testEachInProgressStatusIsFailed()
  {
    String[] statuses = new String[] { ODMStatus.RUNNING.getLabel(), ODMStatus.QUEUED.getLabel(), ODMStatus.NEW.getLabel(), WorkflowTaskStatus.PROCESSING.toString(), WorkflowTaskStatus.STARTED.toString() };

    List<WorkflowTask> tasks = new LinkedList<>();

    for (String status : statuses)
    {
      tasks.add(this.createTask(new WorkflowTask(), status, null));
    }

    daysLater(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS + 1).cleanupWorkflowTasks();

    for (WorkflowTask task : tasks)
    {
      // Includes a started task without a message, which previously failed with
      // a NullPointerException and was never timed out
      Assert.assertEquals("Task with status " + task.getStatus(), ODMStatus.FAILED.getLabel(), reload(task).getStatus());
    }
  }

  @Test
  @Request
  public void testFinishedTasksAreKept()
  {
    WorkflowTask complete = this.createTask(new WorkflowTask(), WorkflowTaskStatus.COMPLETE.toString(), "Done");
    WorkflowTask error = this.createTask(new WorkflowTask(), WorkflowTaskStatus.ERROR.toString(), "Broken");
    WorkflowTask uploading = this.createTask(new WorkflowTask(), WorkflowTaskStatus.UPLOADING.toString(), "Uploading");

    daysLater(365).cleanupWorkflowTasks();

    Assert.assertEquals(WorkflowTaskStatus.COMPLETE.toString(), reload(complete).getStatus());
    Assert.assertEquals("Done", reload(complete).getMessage());
    Assert.assertEquals(WorkflowTaskStatus.ERROR.toString(), reload(error).getStatus());
    Assert.assertEquals(WorkflowTaskStatus.UPLOADING.toString(), reload(uploading).getStatus());
  }

  @Test
  @Request
  public void testShortExpiryForProcessingTask()
  {
    ODMProcessingTask processing = this.createTask(new ODMProcessingTask(), ODMStatus.RUNNING.getLabel(), null);
    WorkflowTask other = this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), null);

    daysLater(LingeringWorkflowTaskCleanupJob.SHORT_EXPIRE_DAYS + 1).cleanupWorkflowTasks();

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(processing).getStatus());
    Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reload(other).getStatus());
  }

  @Test
  @Request
  public void testMediumExpiryForUploadTask()
  {
    ODMUploadTask upload = this.createTask(new ODMUploadTask(), ODMStatus.RUNNING.getLabel(), null);

    daysLater(LingeringWorkflowTaskCleanupJob.MEDIUM_EXPIRE_DAYS - 1).cleanupWorkflowTasks();

    Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reload(upload).getStatus());

    daysLater(LingeringWorkflowTaskCleanupJob.MEDIUM_EXPIRE_DAYS + 1).cleanupWorkflowTasks();

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(upload).getStatus());
  }

  @Test
  @Request
  public void testShortExpiryForFinalizingUpload()
  {
    WorkflowTask task = this.createTask(new WorkflowTask(), WorkflowTaskStatus.STARTED.toString(), WorkflowService.FINALIZING_UPLOAD_MESSAGE);

    daysLater(LingeringWorkflowTaskCleanupJob.SHORT_EXPIRE_DAYS + 1).cleanupWorkflowTasks();

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(task).getStatus());
  }

  /*
   * cleanupCollectionStatus
   */

  @Test
  @Request
  public void testStatusForMissingComponentIsDeleted()
  {
    CollectionStatus status = this.createStatus(UUID.randomUUID().toString(), ODMStatus.RUNNING.getLabel());

    LingeringWorkflowTaskCleanupJob.Result result = daysLater(0).cleanupCollectionStatus();

    Assert.assertNull(getStatus(status.getOid()));
    Assert.assertTrue(result.statusesDeleted() >= 1);
    Assert.assertEquals(0, result.tasksFailed());
  }

  @Test
  @Request
  public void testStatusWithoutTasksIsFailed()
  {
    CollectionStatus status = this.createStatus(getCollectionOid(), ODMStatus.RUNNING.getLabel());

    LingeringWorkflowTaskCleanupJob.Result result = daysLater(0).cleanupCollectionStatus();

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), getStatus(status.getOid()).getStatus());
    Assert.assertTrue(result.statusesFailed() >= 1);
  }

  @Test
  @Request
  public void testStatusWithTasksIsRecalculated()
  {
    this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), null);

    // updateStatus only updates the first status it finds for a collection, so
    // the collection must have exactly one. Applying the task created one, and
    // earlier test classes may have left others.
    deleteStatusesForComponent(getCollectionOid());

    CollectionStatus status = this.createStatus(getCollectionOid(), ODMStatus.NEW.getLabel());

    LingeringWorkflowTaskCleanupJob.Result result = daysLater(0).cleanupCollectionStatus();

    // The status is recalculated from the collection's tasks rather than being
    // failed or deleted
    CollectionStatus reloaded = getStatus(status.getOid());

    Assert.assertNotNull(reloaded);
    Assert.assertNotEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertTrue(reloaded.getLastModificationDate().after(OLD_DATE));
    Assert.assertTrue(result.statusesUpdated() >= 1);
  }

  @Test
  @Request
  public void testFinishedStatusIsKept()
  {
    CollectionStatus complete = this.createStatus(UUID.randomUUID().toString(), ODMStatus.COMPLETED.getLabel());
    CollectionStatus failed = this.createStatus(getCollectionOid(), ODMStatus.FAILED.getLabel());

    daysLater(0).cleanupCollectionStatus();

    // Only in-progress statuses are cleaned up, even when the component is
    // missing
    Assert.assertEquals(ODMStatus.COMPLETED.getLabel(), getStatus(complete.getOid()).getStatus());
    Assert.assertEquals(ODMStatus.FAILED.getLabel(), getStatus(failed.getOid()).getStatus());
  }

  /*
   * run
   */

  @Test
  @Request
  public void testRunCombinesBothCleanups()
  {
    WorkflowTask task = this.createTask(new WorkflowTask(), ODMStatus.RUNNING.getLabel(), null);
    CollectionStatus missing = this.createStatus(UUID.randomUUID().toString(), ODMStatus.RUNNING.getLabel());

    LingeringWorkflowTaskCleanupJob.Result result = daysLater(LingeringWorkflowTaskCleanupJob.DEFAULT_EXPIRE_DAYS + 1).run();

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(task).getStatus());
    Assert.assertNull(getStatus(missing.getOid()));
    Assert.assertTrue(result.tasksFailed() >= 1);
    Assert.assertTrue(result.statusesDeleted() >= 1);
  }
}
