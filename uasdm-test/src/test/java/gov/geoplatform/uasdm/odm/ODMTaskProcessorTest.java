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
package gov.geoplatform.uasdm.odm;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.DevProperties;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.ODMRun;
import gov.geoplatform.uasdm.mock.MockInfoResponse;
import gov.geoplatform.uasdm.mock.MockResponse;
import gov.geoplatform.uasdm.mock.MockTaskOutputResponse;
import gov.geoplatform.uasdm.mock.MockTaskRemoveResponse;
import gov.geoplatform.uasdm.odm.ODMTaskProcessor.TaskResult;
import gov.geoplatform.uasdm.odm.ODMTaskProcessor.TaskStatus;
import gov.geoplatform.uasdm.test.Area51DataSet;
import net.geoprism.registry.service.business.EmailBusinessServiceIF;
import net.geoprism.spring.core.ApplicationContextHolder;

/**
 * Tests {@link ODMTaskProcessor}, which turns the ODM task info into the
 * status of a processing task. ODM is the mocked ODMService, stubbed per test
 * with the task info to return.
 *
 * The test context's email service only logs, so {@link ApplicationContextHolder}
 * is mocked for the test thread to return a mock email service, to check which
 * emails are sent.
 *
 * {@link DevProperties#isLocalODM()} is also mocked for the test thread, so
 * the upload tests download the results from the mocked ODM service whatever
 * dev.isLocalODM is set to in the environment's envcfg.properties.
 */
public class ODMTaskProcessorTest extends Area51DataTest
{
  private static final String                FAILED_SUBJECT    = "Orthorectification Processing Failed";

  private static final String                COMPLETED_SUBJECT = "Orthorectification Processing Completed";

  private Collection                         collection;

  private EmailBusinessServiceIF             email;

  private MockedStatic<ApplicationContextHolder> context;

  private MockedStatic<DevProperties>        devProperties;

  private final List<ODMProcessingTask>      tasks             = new ArrayList<>();

  private final List<ODMUploadTaskIF>        uploadTasks       = new ArrayList<>();

  @Override
  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    this.collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    this.email = Mockito.mock(EmailBusinessServiceIF.class);

    this.context = Mockito.mockStatic(ApplicationContextHolder.class, Answers.CALLS_REAL_METHODS);
    this.context.when(() -> ApplicationContextHolder.getBean(EmailBusinessServiceIF.class)).thenReturn(this.email);

    // Otherwise the all.zip is downloaded from S3 when dev.isLocalODM is not
    // set to true, and the mocked S3 service returns no file for it
    this.devProperties = Mockito.mockStatic(DevProperties.class, Answers.CALLS_REAL_METHODS);
    this.devProperties.when(DevProperties::isLocalODM).thenReturn(true);
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    this.context.close();
    this.devProperties.close();

    for (ODMUploadTaskIF task : this.uploadTasks)
    {
      reload(task).delete();
    }

    for (ODMProcessingTask task : this.tasks)
    {
      ODMRun run = ODMRun.getForTask(task.getOid());

      if (run != null)
      {
        run.delete();
      }

      ODMProcessingTask.get(task.getOid()).delete();
    }

    testData.tearDownInstanceData();
  }

  /*
   * Helpers
   */

  private ODMProcessingTask createTask()
  {
    ODMProcessingTask task = new ODMProcessingTask();
    task.setUploadId(UUID.randomUUID().toString());
    task.setComponent(this.collection.getOid());
    task.setGeoprismUser(Area51DataSet.USER_ADMIN.getServerObject());
    task.setOdmUUID(UUID.randomUUID().toString());
    task.setStatus(ODMStatus.RUNNING.getLabel());
    task.setProcessDem(true);
    task.setProcessOrtho(false);
    task.setProcessPtcloud(true);
    task.setTaskLabel("ODM task processor test");
    task.setMessage("Submitted");
    task.setConfiguration(new ODMProcessConfiguration("test"));
    task.apply();

    this.tasks.add(task);

    return task;
  }

  private TaskResult process(ODMProcessingTask task)
  {
    TaskResult result = new ODMTaskProcessor().handleProcessingTask(task);

    if (result.getDownstreamTask() != null)
    {
      this.uploadTasks.add(result.getDownstreamTask());
    }

    return result;
  }

  private static ODMProcessingTask reload(ODMProcessingTask task)
  {
    return ODMProcessingTask.get(task.getOid());
  }

  private static ODMUploadTask reload(ODMUploadTaskIF task)
  {
    return ODMUploadTask.get( ( (ODMUploadTask) task ).getOid());
  }

  private static List<String> getErrorActions(ODMProcessingTask task)
  {
    return reload(task).getActions().stream() //
        .filter(action -> TaskActionType.ERROR.getType().equals(action.getActionType())) //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }

  private void stubInfo(InfoResponse response)
  {
    doReturn(response).when(this.odmService).taskInfo(anyString());
  }

  private void stubStatus(ODMStatus status, long imagesCount)
  {
    this.stubInfo(info(status, imagesCount, 1L, "Mock Error message"));
  }

  private static MockInfoResponse info(ODMStatus status, long imagesCount, long processingTime, String statusError)
  {
    return new MockInfoResponse()
    {
      @Override
      public ODMStatus getStatus()
      {
        return status;
      }

      @Override
      public Long getImagesCount()
      {
        return imagesCount;
      }

      @Override
      public Long getProcessingTime()
      {
        return processingTime;
      }

      @Override
      public String getStatusError()
      {
        return statusError;
      }
    };
  }

  /**
   * Task info for an HTTP call which failed
   */
  private static MockInfoResponse httpError(int statusCode, String body, boolean unreachable)
  {
    return new MockInfoResponse()
    {
      @Override
      public Response getHTTPResponse()
      {
        MockResponse response = new MockResponse()
        {
          @Override
          public boolean isError()
          {
            return true;
          }

          @Override
          public boolean isUnreachableHost()
          {
            return unreachable;
          }
        };
        response.setStatusCode(statusCode);
        response.setResponse(body);

        return response;
      }
    };
  }

  private void verifyEmail(String subject)
  {
    verify(this.email).sendEmail(eq(subject), anyString(), eq(new String[] { Area51DataSet.USER_ADMIN.getServerObject().getEmail() }));
  }

  private void verifyNoEmail()
  {
    verify(this.email, never()).sendEmail(any(), any(), any());
  }

  private void verifyRemovedFromOdm(ODMProcessingTask task)
  {
    verify(this.odmService).taskRemove(task.getOdmUUID());
  }

  private void verifyNotRemovedFromOdm()
  {
    verify(this.odmService, never()).taskRemove(anyString());
  }

  /*
   * TaskResult
   */

  @Test
  public void testTaskResultDefaults()
  {
    TaskResult result = new TaskResult();

    Assert.assertEquals(TaskStatus.ACTIVE, result.getStatus());
    Assert.assertNull(result.getDownstreamTask());
  }

  /*
   * Statuses which keep the task active
   */

  @Test
  @Request
  public void testRunningWithManyImages()
  {
    this.stubStatus(ODMStatus.RUNNING, 5);

    ODMProcessingTask task = this.createTask();

    TaskResult result = this.process(task);

    Assert.assertEquals(TaskStatus.ACTIVE, result.getStatus());
    Assert.assertNull(result.getDownstreamTask());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Processing of 5 images. An email will be sent when the processing is complete", reloaded.getMessage());

    this.verifyNoEmail();
    this.verifyNotRemovedFromOdm();
  }

  @Test
  @Request
  public void testRunningWithOneImage()
  {
    // ODM reports a single image while an auto-scaling node is starting
    this.stubStatus(ODMStatus.RUNNING, 1);

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ACTIVE, this.process(task).getStatus());
    Assert.assertEquals("Your images are being processed. Check back later for updates. An email will be sent when the processing is complete.", reload(task).getMessage());
  }

  @Test
  @Request
  public void testQueued()
  {
    this.stubStatus(ODMStatus.QUEUED, 5);

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ACTIVE, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.QUEUED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Job is queued.", reloaded.getMessage());

    this.verifyNoEmail();
  }

  /*
   * Completed
   */

  @Test
  @Request
  public void testCompleted()
  {
    long processingTime = TimeUnit.HOURS.toMillis(1) + TimeUnit.MINUTES.toMillis(2);

    this.stubInfo(info(ODMStatus.COMPLETED, 5, processingTime, null));

    ODMProcessingTask task = this.createTask();

    TaskResult result = this.process(task);

    Assert.assertEquals(TaskStatus.UPLOAD, result.getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.COMPLETED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Processing of 5 images completed in 1 hours, 2 minutes", reloaded.getMessage());

    // The results are uploaded by a new upload task
    Assert.assertTrue(result.getDownstreamTask() instanceof ODMUploadTask);

    ODMUploadTask uploadTask = reload(result.getDownstreamTask());

    Assert.assertEquals(task.getUploadId(), uploadTask.getUploadId());
    Assert.assertEquals(this.collection.getOid(), uploadTask.getComponent());
    Assert.assertEquals(task.getOdmUUID(), uploadTask.getOdmUUID());
    Assert.assertEquals(task.getOid(), uploadTask.getProcessingTask().getOid());
    Assert.assertEquals(task.getGeoprismUserOid(), uploadTask.getGeoprismUserOid());
    Assert.assertEquals(ODMStatus.RUNNING.getLabel(), uploadTask.getStatus());
    Assert.assertEquals(task.getProcessDem(), uploadTask.getProcessDem());
    Assert.assertEquals(task.getProcessOrtho(), uploadTask.getProcessOrtho());
    Assert.assertEquals(task.getProcessPtcloud(), uploadTask.getProcessPtcloud());
    Assert.assertEquals("UAV data orthorectification upload for collection [" + this.collection.getName() + "]", uploadTask.getTaskLabel());

    // The email is sent once the upload finishes, not now
    this.verifyNoEmail();
    this.verifyNotRemovedFromOdm();
  }

  @Test
  @Request
  public void testCompletedRecordsOdmOutput()
  {
    this.stubStatus(ODMStatus.COMPLETED, 5);

    doReturn(new MockTaskOutputResponse()
    {
      @Override
      public JSONArray getOutput()
      {
        return new JSONArray(List.of("line 1", "line 2"));
      }
    }).when(this.odmService).taskOutput(anyString());

    ODMProcessingTask task = this.createTask();

    this.process(task);

    verify(this.odmService).taskOutput(task.getOdmUUID());

    Assert.assertEquals("line 1&#13;&#10;line 2&#13;&#10;", reload(task).getOdmOutput());
  }

  /*
   * Statuses which end the task with an error
   */

  @Test
  @Request
  public void testFailed()
  {
    this.stubInfo(info(ODMStatus.FAILED, 5, 1L, "Not enough images"));

    ODMProcessingTask task = this.createTask();

    TaskResult result = this.process(task);

    Assert.assertEquals(TaskStatus.ERROR, result.getStatus());
    Assert.assertNull(result.getDownstreamTask());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Not enough images", reloaded.getMessage());

    this.verifyEmail(FAILED_SUBJECT);
    this.verifyRemovedFromOdm(task);
  }

  @Test
  @Request
  public void testFailedOutOfMemory()
  {
    // ODM errors which usually mean the node ran out of memory are reworded
    this.stubInfo(info(ODMStatus.FAILED, 5, 1L, "Not enough memory"));

    ODMProcessingTask task = this.createTask();

    this.process(task);

    Assert.assertEquals(ODMMessageConverter.OUT_OF_MEMORY, reload(task).getMessage());
  }

  @Test
  @Request
  public void testCanceled()
  {
    this.stubStatus(ODMStatus.CANCELED, 5);

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.CANCELED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Job was canceled.", reloaded.getMessage());

    // There is no email for a canceled task, and it is left in ODM
    this.verifyNoEmail();
    this.verifyNotRemovedFromOdm();
  }

  @Test
  @Request
  public void testNullStatus()
  {
    this.stubStatus(null, 5);

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());
    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(task).getStatus());

    this.verifyEmail(FAILED_SUBJECT);
    this.verifyRemovedFromOdm(task);
  }

  @Test
  @Request
  public void testUnexpectedStatus()
  {
    this.stubInfo(info(ODMStatus.NEW, 5, 1L, "Mock status error"));

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("ODM returned an unexpected response status [NEW]. Mock status error", reloaded.getMessage());

    this.verifyEmail(FAILED_SUBJECT);
    this.verifyRemovedFromOdm(task);
  }

  /*
   * ODM errors
   */

  @Test
  @Request
  public void testUnreachableHost()
  {
    this.stubInfo(httpError(502, "Bad gateway", true));

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Could not connect to the odm server. Please contact your server administrator.", reloaded.getMessage());

    this.verifyEmail(FAILED_SUBJECT);
    this.verifyNotRemovedFromOdm();
  }

  @Test
  @Request
  public void testOdmError()
  {
    this.stubInfo(new MockInfoResponse()
    {
      @Override
      public boolean hasError()
      {
        return true;
      }

      @Override
      public String getError()
      {
        return "Task not found";
      }
    });

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Task not found", reloaded.getMessage());

    this.verifyEmail(FAILED_SUBJECT);
  }

  @Test
  @Request
  public void testHttpError()
  {
    this.stubInfo(httpError(500, "Server error", false));

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("The job encountered an unspecified error.", reloaded.getMessage());
    Assert.assertEquals("HTTP communication with ODM has failed [500]. Server error", reloaded.getOdmOutput());

    this.verifyEmail(FAILED_SUBJECT);
  }

  @Test
  @Request
  public void testUnexpectedException()
  {
    doThrow(new RuntimeException("Connection reset")).when(this.odmService).taskInfo(anyString());

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("The job encountered an unspecified error.", reloaded.getMessage());
    Assert.assertTrue(reloaded.getOdmOutput(), reloaded.getOdmOutput().startsWith("HTTP communication with ODM has failed. "));
  }

  @Test
  @Request
  public void testSmartException()
  {
    GenericException exception = new GenericException();
    exception.setUserMessage("A user facing problem");

    doThrow(exception).when(this.odmService).taskInfo(anyString());

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    // The message of a SmartException is shown to the user
    ODMProcessingTask reloaded = reload(task);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertTrue(reloaded.getMessage(), reloaded.getMessage().contains("A user facing problem"));
  }

  /*
   * Clean up of ODM
   */

  @Test
  @Request
  public void testRemoveFromOdmFailure()
  {
    this.stubStatus(ODMStatus.FAILED, 5);

    doReturn(new MockTaskRemoveResponse()
    {
      @Override
      public boolean isSuccess()
      {
        return false;
      }

      @Override
      public Response getHTTPResponse()
      {
        MockResponse response = new MockResponse();
        response.setStatusCode(404);

        return response;
      }
    }).when(this.odmService).taskRemove(anyString());

    ODMProcessingTask task = this.createTask();

    // The task still fails as normal
    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    Assert.assertTrue(getErrorActions(task).contains("Error occurred while cleaning up data from ODM. ODM returned status code [404]."));
  }

  @Test
  @Request
  public void testRemoveFromOdmException()
  {
    this.stubStatus(ODMStatus.FAILED, 5);

    doThrow(new RuntimeException("ODM is down")).when(this.odmService).taskRemove(anyString());

    ODMProcessingTask task = this.createTask();

    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());

    Assert.assertTrue(getErrorActions(task).stream().anyMatch(action -> action.startsWith("Problem occured while cleaning up data from ODM.")));
  }

  @Test
  @Request
  public void testRemoveOdmWorkerAllZip()
  {
    doReturn(true).when(this.remoteFileService).objectExists("worker-uuid/all.zip");

    ODMTaskProcessor.removeOdmWorkerAllZip("worker-uuid");

    verify(this.remoteFileService).deleteObject("worker-uuid/all.zip");
  }

  @Test
  @Request
  public void testRemoveOdmWorkerAllZipWhenMissing()
  {
    // The mocked remote file service reports that no object exists
    ODMTaskProcessor.removeOdmWorkerAllZip("worker-uuid");

    verify(this.remoteFileService).objectExists("worker-uuid/all.zip");
    verify(this.remoteFileService, never()).deleteObject(anyString());
  }

  /*
   * Email
   */

  @Test
  @Request
  public void testEmailFailure()
  {
    this.stubStatus(ODMStatus.FAILED, 5);

    doThrow(new RuntimeException("Mail server down")).when(this.email).sendEmail(any(), any(), any());

    ODMProcessingTask task = this.createTask();

    // The task still fails as normal, with an action about the email
    Assert.assertEquals(TaskStatus.ERROR, this.process(task).getStatus());
    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reload(task).getStatus());

    Assert.assertTrue(getErrorActions(task).stream().anyMatch(action -> action.startsWith("Problem occured while sending email.")));
  }

  /*
   * Upload task
   */

  @Test
  @Request
  public void testHandleUploadTask()
  {
    this.stubStatus(ODMStatus.COMPLETED, 5);

    ODMProcessingTask task = this.createTask();

    // Initiating the task creates the run the uploaded results are added to
    ODMRun.createAndApplyFor(task, "test");

    ODMUploadTaskIF uploadTask = this.process(task).getDownstreamTask();

    new ODMTaskProcessor().handleUploadTask(uploadTask);

    ODMUploadTask reloaded = reload(uploadTask);

    Assert.assertEquals(reloaded.getMessage(), ODMStatus.COMPLETED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("The upload successfully completed.  All files except those mentioned were archived.", reloaded.getMessage());

    // The results are downloaded from ODM, which is then cleaned up
    verify(this.odmService).taskDownload(task.getOdmUUID());
    verify(this.odmService).taskRemove(task.getOdmUUID());

    this.verifyEmail(COMPLETED_SUBJECT);
  }

  @Test
  @Request
  public void testHandleUploadTaskFailure()
  {
    this.stubStatus(ODMStatus.COMPLETED, 5);

    doThrow(new RuntimeException("Download failed")).when(this.odmService).taskDownload(anyString());

    ODMProcessingTask task = this.createTask();

    ODMUploadTaskIF uploadTask = this.process(task).getDownstreamTask();

    new ODMTaskProcessor().handleUploadTask(uploadTask);

    ODMUploadTask reloaded = reload(uploadTask);

    Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
    Assert.assertNotNull(reloaded.getMessage());

    // ODM is still cleaned up, but no email is sent for a failed upload
    verify(this.odmService).taskRemove(task.getOdmUUID());

    this.verifyNoEmail();
  }
}
