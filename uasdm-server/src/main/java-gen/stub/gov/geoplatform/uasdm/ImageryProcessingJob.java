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
package gov.geoplatform.uasdm;

import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.lang.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.runwaysdk.RunwayException;
import com.runwaysdk.constants.CommonProperties;
import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.session.Session;
import com.runwaysdk.system.VaultFile;
import com.runwaysdk.system.scheduler.ExecutionContext;
import com.runwaysdk.system.scheduler.JobHistory;
import com.runwaysdk.system.scheduler.JobHistoryRecord;

import gov.geoplatform.uasdm.bus.AbstractUploadTask;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.CollectionUploadEvent;
import gov.geoplatform.uasdm.bus.CollectionUploadEventQuery;
import gov.geoplatform.uasdm.bus.ImageryUploadEvent;
import gov.geoplatform.uasdm.bus.ImageryUploadEventQuery;
import gov.geoplatform.uasdm.bus.ImageryWorkflowTask;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.CollectionFormat;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.ProcessConfiguration;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration;
import gov.geoplatform.uasdm.processing.raw.UploadValidationProcessor;
import gov.geoplatform.uasdm.processing.raw.UploadValidationProcessor.UploadValidationResult;
import gov.geoplatform.uasdm.resource.EditableArchiveFileResource;
import gov.geoplatform.uasdm.resource.LoggedApplicationFileResourceDecorator;
import gov.geoplatform.uasdm.ws.GlobalNotificationMessage;
import gov.geoplatform.uasdm.ws.MessageType;
import gov.geoplatform.uasdm.ws.NotificationFacade;
import gov.geoplatform.uasdm.ws.UserNotificationMessage;
import net.geoprism.spring.core.ApplicationContextHolder;

public class ImageryProcessingJob extends ImageryProcessingJobBase
{
  private static final Logger logger           = LoggerFactory.getLogger(ImageryProcessingJob.class);

  private static final long   serialVersionUID = -339555201;

  public ImageryProcessingJob()
  {
    super();
  }

  public ProcessConfiguration getConfiguration()
  {
    String json = this.getConfigurationJson();

    if (!StringUtils.isEmpty(json))
    {
      return ProcessConfiguration.parse(json);
    }

    return new ODMProcessConfiguration();
  }

  public void setConfiguration(ProcessConfiguration configuration)
  {
    this.setConfigurationJson(configuration.toJson().toString());
  }

  public static List<String> getSupportedExtensions(String uploadTarget, CollectionFormat format, ProcessConfiguration config)
  {
    // First check the upload target. If they're manually uploading a product,
    // it doesn't matter what the collection format is.
    if (uploadTarget.startsWith(ImageryComponent.DEM))
      return Arrays.asList("tif", "tiff", "xml");
    else if (ImageryComponent.ORTHO.equals(uploadTarget))
      return Arrays.asList("png", "tif", "tiff", "xml");
    else if (ImageryComponent.PTCLOUD.equals(uploadTarget))
      return Arrays.asList("laz", "las");
    else if (ImageryComponent.VIDEO.equals(uploadTarget))
      return Arrays.asList("mp4");
    else if (config != null && config.isLidar())
      return Arrays.asList("las", "laz");

    // If they're uploading to raw, then we need to check the collection format
    if (format != null)
    {
      if (format.isLidar())
        return Arrays.asList("las", "laz");
      else if (format.isVideo())
        return Arrays.asList("mp4");
      else if (format.isMultispectral() || format.isRadiometric())
        return Arrays.asList("tif", "tiff");
      else
        return Arrays.asList("jpg", "jpeg", "png");
    }

    return Arrays.asList("jpg", "jpeg", "png", "tif", "tiff", "mp4");
  }

  public static List<String> getSupportedExtensions(String uploadTarget, boolean isMultispectral, boolean isRadiometric, boolean isVideo, ProcessConfiguration config)
  {
    if (isMultispectral || isRadiometric || uploadTarget.startsWith(ImageryComponent.DEM))
    {
      return Arrays.asList("tif", "tiff", "xml");
    }
    else if (uploadTarget.equals(ImageryComponent.ORTHO))
    {
      return Arrays.asList("png", "tif", "tiff", "xml");
    }
    else if (uploadTarget.equals(ImageryComponent.PTCLOUD))
    {
      return Arrays.asList("laz", "las");
    }
    else if (uploadTarget.equals(ImageryComponent.VIDEO) || isVideo)
    {
      return Arrays.asList("mp4");
    }

    if (config.isLidar())
    {
      return Arrays.asList("las", "laz");
    }
    else
    {
      return Arrays.asList("jpg", "jpeg", "png", "tif", "tiff", "mp4");
    }
  }

  /**
   * 
   * @param uploadInfo
   *          TODO
   * @param parser
   * @param inFile
   *          Can be either an archive (.zip or .tar.gz) or an individual file
   *          such as a ptcloud or .tif
   * @return
   * @throws FileNotFoundException
   */
  public static JobHistory processFiles(String runAsUserOid, AbstractWorkflowTask task, ProcessConfiguration configuration, String fileName, InputStream istream)
  {
    VaultFile vfImageryZip = null;

    try
    {
      logger.info("Task [" + task.getOid() + "]: Writing file [" + fileName + "] to the vault");

      vfImageryZip = VaultFile.createAndApply(fileName, istream);

      logger.info("Task [" + task.getOid() + "]: Vault file for [" + fileName + "] created at: " + vfImageryZip.getAbsolutePath());

      ImageryProcessingJob job = new ImageryProcessingJob();
      job.setRunAsUserId(runAsUserOid);
      job.setWorkflowTask(task);
      job.setImageryFile(vfImageryZip.getOid());
      job.setUploadTarget(task.getUploadTarget());
      job.setProcessUpload(!task.getUploadTarget().equals(Collection.RAW));
      job.setConfiguration(configuration);
      // job.setOutFileNamePrefix(configuration.getOutFileNamePrefix());
      job.apply();

      JobHistory history = job.start();

      return history;
    }
    catch (Throwable t)
    {
      t.printStackTrace();

      try
      {
        if (vfImageryZip != null)
        {
          logger.info("Task [" + task.getOid() + "]: Error caught - deleting vault file [" + vfImageryZip.getOid() + "][" + vfImageryZip.getFileName() + "] from the vault");

          vfImageryZip.delete();
        }
      }
      catch (Throwable t2)
      {
      }

      task.lock();
      task.setStatus(WorkflowTaskStatus.ERROR.toString());
      task.setMessage("An error occurred while uploading the imagery to S3. " + RunwayException.localizeThrowable(t, CommonProperties.getDefaultLocale()));
      task.apply();

      logger.error("An error occurred while uploading the imagery to S3.", t);
    }

    return null;
  }

  @Override
  public boolean canResume(JobHistoryRecord record)
  {
    return true;
  }

  @Override
  public void execute(ExecutionContext executionContext)
  {
    NotificationFacade.queue(new GlobalNotificationMessage(MessageType.JOB_CHANGE, null));

    final AbstractWorkflowTask task = this.getWorkflowTask();
    ApplicationFileResource res = new LoggedApplicationFileResourceDecorator(VaultFile.get(this.getImageryFile()));

    try
    {
      final String ext = res.getNameExtension().toLowerCase();

      if (ext.endsWith("gz") || ext.endsWith("zip"))
      {
        res = new EditableArchiveFileResource(res);
      }

      var validator = ApplicationContextHolder.getBean(UploadValidationProcessor.class);
      UploadValidationResult result = validator.process(res, (AbstractUploadTask) this.getWorkflowTask(), getConfiguration());

      if (result.isValid())
      {
        this.uploadToS3(result.getDownstreamFile(), this.getUploadTarget(), this.getConfiguration());
      }
    }
    catch (Throwable t)
    {
      task.lock();
      task.setStatus(WorkflowTaskStatus.ERROR.toString());
      task.setMessage("An error occurred while uploading the imagery to S3. " + RunwayException.localizeThrowable(t, Session.getCurrentLocale()));
      task.apply();

      logger.error("An error occurred while uploading the imagery to S3.", t);

      if (Session.getCurrentSession() != null)
      {
        NotificationFacade.queue(new UserNotificationMessage(Session.getCurrentSession(), MessageType.UPLOAD_JOB_CHANGE, task.toJSON()));
      }
    }
    finally
    {
      res.delete();
    }
  }

  @Override
  public void afterJobExecute(JobHistory history)
  {
    super.afterJobExecute(history);

    NotificationFacade.queue(new GlobalNotificationMessage(MessageType.JOB_CHANGE, null));
  }

  private void uploadToS3(ApplicationFileResource res, String uploadTarget, ProcessConfiguration configuration)
  {
    NotificationFacade.queue(new GlobalNotificationMessage(MessageType.JOB_CHANGE, null));

    AbstractWorkflowTask task = this.getWorkflowTask();

    try
    {
      if (task instanceof ImageryWorkflowTask)
      {
        ImageryWorkflowTask imageryWorkflowTask = (ImageryWorkflowTask) task;

        ImageryUploadEvent event = this.getOrCreateEvent(imageryWorkflowTask);
        event.setGeoprismUser(imageryWorkflowTask.getGeoprismUser());
        event.setUploadId(imageryWorkflowTask.getUploadId());
        event.setImagery(imageryWorkflowTask.getImagery());
        event.apply();

        event.handleUploadFinish(imageryWorkflowTask, uploadTarget, res, configuration, this.getProcessUpload());
      }
      else
      {
        WorkflowTask collectionWorkflowTask = (WorkflowTask) task;

        CollectionUploadEvent event = this.getOrCreateEvent(collectionWorkflowTask);
        event.setGeoprismUser(collectionWorkflowTask.getGeoprismUser());
        event.setUploadId(collectionWorkflowTask.getUploadId());
        event.setComponent(collectionWorkflowTask.getComponent());
        event.apply();

        event.handleUploadFinish(collectionWorkflowTask, uploadTarget, res, this.getProcessUpload(), configuration);
      }
    }
    catch (Throwable t)
    {
      task.lock();
      task.setStatus(WorkflowTaskStatus.ERROR.toString());
      task.setMessage("An error occurred while uploading the imagery to S3. " + RunwayException.localizeThrowable(t, Session.getCurrentLocale()));
      task.apply();

      logger.error("An error occurred while uploading the imagery to S3.", t);

      if (Session.getCurrentSession() != null)
      {
        NotificationFacade.queue(new UserNotificationMessage(Session.getCurrentSession(), MessageType.UPLOAD_JOB_CHANGE, task.toJSON()));
      }
    }
  }

  private CollectionUploadEvent getOrCreateEvent(WorkflowTask collectionWorkflowTask)
  {
    CollectionUploadEventQuery eq = new CollectionUploadEventQuery(new QueryFactory());
    eq.WHERE(eq.getUploadId().EQ(collectionWorkflowTask.getUploadId()));
    CollectionUploadEvent event;
    if (eq.getCount() > 0)
    {
      OIterator<? extends CollectionUploadEvent> it = eq.getIterator();
      try
      {
        event = it.next();
        event.lock();
      }
      finally
      {
        it.close();
      }
    }
    else
    {
      event = new CollectionUploadEvent();
    }
    return event;
  }

  private ImageryUploadEvent getOrCreateEvent(ImageryWorkflowTask imageryWorkflowTask)
  {
    ImageryUploadEventQuery eq = new ImageryUploadEventQuery(new QueryFactory());
    eq.WHERE(eq.getUploadId().EQ(imageryWorkflowTask.getUploadId()));
    ImageryUploadEvent event;
    if (eq.getCount() > 0)
    {
      OIterator<? extends ImageryUploadEvent> it = eq.getIterator();
      try
      {
        event = it.next();
        event.lock();
      }
      finally
      {
        it.close();
      }
    }
    else
    {
      event = new ImageryUploadEvent();
    }
    return event;
  }
}
