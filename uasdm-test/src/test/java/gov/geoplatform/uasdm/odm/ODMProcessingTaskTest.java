/**
 * Copyright 2020 The Department of Interior
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package gov.geoplatform.uasdm.odm;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

import com.runwaysdk.resource.ArchiveFileResource;
import com.runwaysdk.resource.FileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.ODMRun;
import gov.geoplatform.uasdm.mock.MockInfoResponse;
import gov.geoplatform.uasdm.mock.MockNewResponse;
import gov.geoplatform.uasdm.mock.MockResponse;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.RadiometricCalibration;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.util.FileTestUtils;

/**
 * Tests {@link ODMProcessingTask}. ODM is the mocked ODMService. In tests the
 * ODMStatusServer polls a task once, synchronously, as soon as it is added, so
 * tests of a successful start stub ODM to report the task as running: polling
 * then stops instead of downloading and post-processing the results.
 */
public class ODMProcessingTaskTest extends Area51DataTest
{
  private static final String       MULTISPECTRAL_WARNING = "Your collection was captured with a multispectral sensor";

  private static final String       RADIOMETRIC_WARNING   = "Your collection was captured with a radiometric sensor";

  private Collection                collection;

  private final List<ODMProcessingTask> tasks             = new ArrayList<>();

  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }

  @After
  @Request
  public void tearDown()
  {
    for (ODMProcessingTask task : tasks)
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

  private ODMProcessingTask createTask(ODMProcessConfiguration configuration)
  {
    ODMProcessingTask task = new ODMProcessingTask();
    task.setUploadId(UUID.randomUUID().toString());
    task.setComponent(collection.getOid());
    task.setGeoprismUser(Area51DataSet.USER_ADMIN.getServerObject());
    task.setStatus(ODMStatus.RUNNING.getLabel());
    task.setProcessDem(true);
    task.setProcessOrtho(true);
    task.setProcessPtcloud(true);
    task.setTaskLabel("ODM processing test");
    task.setMessage("Submitted");

    if (configuration != null)
    {
      task.setConfiguration(configuration);
    }

    task.apply();

    this.tasks.add(task);

    return task;
  }

  private ArchiveFileResource getImages() throws Exception
  {
    File file = FileTestUtils.createZip(this.getClass().getResource("/raw").toURI());

    return new ArchiveFileResource(new FileResource(file));
  }

  private static ODMProcessingTask reload(ODMProcessingTask task)
  {
    return ODMProcessingTask.get(task.getOid());
  }

  private static List<String> getActions(ODMProcessingTask task, TaskActionType type)
  {
    return reload(task).getActions().stream() //
        .filter(action -> type.getType().equals(action.getActionType())) //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }

  private void stubTaskNew(NewResponse response)
  {
    doReturn(response).when(odmService).taskNew(any(), anyBoolean(), any(), any(), any());
  }

  private void stubTaskRunning()
  {
    doReturn(new MockInfoResponse()
    {
      @Override
      public ODMStatus getStatus()
      {
        return ODMStatus.RUNNING;
      }
    }).when(odmService).taskInfo(anyString());
  }

  /**
   * A response for an HTTP call which reached ODM but failed.
   */
  private static MockNewResponse httpError(int statusCode, String body, boolean unreachable)
  {
    return new MockNewResponse()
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

  /*
   * Configuration
   */

  @Test
  @Request
  public void testGetConfigurationDefault()
  {
    ODMProcessingTask task = createTask(null);

    ODMProcessConfiguration configuration = task.getConfiguration();

    Assert.assertNotNull(configuration);
    Assert.assertEquals(RadiometricCalibration.NONE, configuration.getRadiometricCalibration());
  }

  @Test
  @Request
  public void testSetConfiguration()
  {
    ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
    configuration.setProductName("odm_task_test");
    configuration.setResolution(new BigDecimal("2.5"));
    configuration.setRadiometricCalibration(RadiometricCalibration.CAMERA_SUN);

    ODMProcessingTask task = createTask(configuration);

    ODMProcessConfiguration stored = reload(task).getConfiguration();

    Assert.assertEquals("odm_task_test", stored.getProductName());
    Assert.assertEquals(0, new BigDecimal("2.5").compareTo(stored.getResolution()));
    Assert.assertEquals(RadiometricCalibration.CAMERA_SUN, stored.getRadiometricCalibration());
  }

  @Test
  @Request
  public void testGetImageryComponentOid()
  {
    Assert.assertEquals(collection.getOid(), createTask(null).getImageryComponentOid());
  }

  /*
   * getFileList
   */

  @Test
  @Request
  public void testGetFileListEmpty()
  {
    Assert.assertTrue(createTask(null).getFileList().isEmpty());
  }

  @Test
  @Request
  public void testGetFileList()
  {
    ODMProcessingTask task = createTask(null);
    task.appLock();
    task.setProcessFilenameArray(new JSONArray(List.of("DJI_0583.jpeg", "DJI_0593.jpeg")).toString());
    task.apply();

    Assert.assertEquals(List.of("DJI_0583.jpeg", "DJI_0593.jpeg"), reload(task).getFileList());
  }

  /*
   * validate
   */

  @Test
  @Request
  public void testValidateRgbDoesNotWarn() throws Exception
  {
    ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));

    task.validate(getImages(), false, false);

    Assert.assertTrue(getActions(task, TaskActionType.WARNING).isEmpty());
  }

  @Test
  @Request
  public void testValidateMultispectralWithoutCalibration() throws Exception
  {
    ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));

    task.validate(getImages(), true, false);

    List<String> warnings = getActions(task, TaskActionType.WARNING);

    Assert.assertEquals(1, warnings.size());
    Assert.assertTrue(warnings.get(0).startsWith(MULTISPECTRAL_WARNING));
    Assert.assertFalse(warnings.get(0).contains(RADIOMETRIC_WARNING));
  }

  @Test
  @Request
  public void testValidateRadiometricWithoutCalibration() throws Exception
  {
    ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));

    task.validate(getImages(), false, true);

    List<String> warnings = getActions(task, TaskActionType.WARNING);

    Assert.assertEquals(1, warnings.size());
    Assert.assertTrue(warnings.get(0).startsWith(RADIOMETRIC_WARNING));
    Assert.assertFalse(warnings.get(0).contains(MULTISPECTRAL_WARNING));
  }

  @Test
  @Request
  public void testValidateMultispectralAndRadiometricWithoutCalibration() throws Exception
  {
    ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));

    task.validate(getImages(), true, true);

    // Both warnings are combined into a single action
    List<String> warnings = getActions(task, TaskActionType.WARNING);

    Assert.assertEquals(1, warnings.size());
    Assert.assertTrue(warnings.get(0).startsWith(MULTISPECTRAL_WARNING));
    Assert.assertTrue(warnings.get(0).contains(" " + RADIOMETRIC_WARNING));
  }

  @Test
  @Request
  public void testValidateWithCalibrationDoesNotWarn() throws Exception
  {
    ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
    configuration.setRadiometricCalibration(RadiometricCalibration.CAMERA);

    ODMProcessingTask task = createTask(configuration);

    task.validate(getImages(), true, true);

    Assert.assertTrue(getActions(task, TaskActionType.WARNING).isEmpty());
  }

  /*
   * initiate
   */

  @Test
  public void testInitiate() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      MockNewResponse response = new MockNewResponse();
      stubTaskNew(response);
      stubTaskRunning();

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");

      ODMProcessingTask task = createTask(configuration);
      task.initiate(getImages(), false, false);

      verify(odmService).taskNew(any(ArchiveFileResource.class), eq(false), any(ODMProcessConfiguration.class), any(Collection.class), any());

      ODMProcessingTask reloaded = reload(task);

      Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reloaded.getStatus());
      Assert.assertEquals(response.getUUID(), reloaded.getOdmUUID());

      // A run records the processing, sized by the number and size of the
      // images, and is still in progress
      String instanceType = AutoscalerAwsConfigService.autoscalerMappingForConfig(response.getPayload().getRawCount(), (int) response.getPayload().getColSizeMb()).getSlug();

      ODMRun run = ODMRun.getForTask(task.getOid());

      Assert.assertNotNull(run);
      Assert.assertEquals(instanceType, run.getInstanceType());
      Assert.assertEquals(reloaded.getConfigurationJson(), run.getConfig());
      Assert.assertNotNull(run.getRunStart());
      Assert.assertNull(run.getRunEnd());

      // The task was handed to the status server, which polled ODM
      verify(odmService).taskInfo(response.getUUID());
    });
  }

  @Test
  public void testInitiatePassesMultispectral() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubTaskRunning();

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), true, false);

      verify(odmService).taskNew(any(ArchiveFileResource.class), eq(true), any(ODMProcessConfiguration.class), any(Collection.class), any());

      // Processing goes ahead, with a warning about calibration
      Assert.assertEquals(ODMStatus.RUNNING.getLabel(), reload(task).getStatus());
      Assert.assertEquals(1, getActions(task, TaskActionType.WARNING).size());
    });
  }

  @Test
  public void testInitiateOdmError() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubTaskNew(new MockNewResponse()
      {
        @Override
        public boolean hasError()
        {
          return true;
        }

        @Override
        public String getError()
        {
          return "Not enough images";
        }
      });

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      ODMProcessingTask reloaded = reload(task);

      Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
      Assert.assertEquals("Not enough images", reloaded.getMessage());
      Assert.assertNull(ODMRun.getForTask(task.getOid()));
      verify(odmService, Mockito.never()).taskInfo(anyString());
    });
  }

  @Test
  public void testInitiateHttpError() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubTaskNew(httpError(500, "Internal Server Error", false));

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      ODMProcessingTask reloaded = reload(task);

      Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
      Assert.assertEquals("The job encountered an unspecified error. [500]. Internal Server Error.", reloaded.getMessage());
      Assert.assertNull(ODMRun.getForTask(task.getOid()));
    });
  }

  @Test
  public void testInitiateUnreachableHost() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubTaskNew(httpError(0, "Connection refused", true));

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      ODMProcessingTask reloaded = reload(task);

      Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
      Assert.assertFalse(reloaded.getMessage().isBlank());
      Assert.assertNull(ODMRun.getForTask(task.getOid()));
    });
  }

  @Test
  public void testInitiateWithoutImages() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doThrow(new EmptyFileSetException()).when(odmService).taskNew(any(), anyBoolean(), any(), any(), any());

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      // Nothing to process is not a failure
      ODMProcessingTask reloaded = reload(task);

      Assert.assertEquals(ODMStatus.COMPLETED.getLabel(), reloaded.getStatus());
      Assert.assertEquals("No image files to be processed.", reloaded.getMessage());
    });
  }

  @Test
  public void testInitiateUnexpectedError() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doThrow(new RuntimeException("ODM exploded")).when(odmService).taskNew(any(), anyBoolean(), any(), any(), any());

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      ODMProcessingTask reloaded = reload(task);

      Assert.assertEquals(ODMStatus.FAILED.getLabel(), reloaded.getStatus());
      Assert.assertFalse(reloaded.getMessage().isBlank());
    });
  }

  /*
   * setOdmRunEndTime
   */

  @Test
  public void testFinalStatusEndsRun() throws Exception
  {
    for (ODMStatus status : new ODMStatus[] { ODMStatus.COMPLETED, ODMStatus.FAILED, ODMStatus.CANCELED })
    {
      TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
        stubTaskRunning();

        ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
        task.initiate(getImages(), false, false);

        Assert.assertNull(ODMRun.getForTask(task.getOid()).getRunEnd());

        ODMProcessingTask reloaded = reload(task);
        reloaded.appLock();
        reloaded.setStatus(status.getLabel());
        reloaded.apply();

        Assert.assertNotNull(status.getLabel(), ODMRun.getForTask(task.getOid()).getRunEnd());
      });
    }
  }

  @Test
  public void testNonFinalStatusKeepsRunOpen() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubTaskRunning();

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      ODMProcessingTask reloaded = reload(task);
      reloaded.appLock();
      reloaded.setStatus(ODMStatus.QUEUED.getLabel());
      reloaded.apply();

      Assert.assertNull(ODMRun.getForTask(task.getOid()).getRunEnd());
    });
  }

  @Test
  @Request
  public void testFinalStatusWithoutRun()
  {
    // A task which never reached ODM has no run to end
    ODMProcessingTask task = createTask(null);
    task.appLock();
    task.setStatus(ODMStatus.FAILED.getLabel());
    task.apply();

    Assert.assertNull(ODMRun.getForTask(task.getOid()));
  }

  /*
   * toJSON
   */

  @Test
  public void testToJSONWithRun() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubTaskRunning();

      ODMProcessingTask task = createTask(new ODMProcessConfiguration("test"));
      task.initiate(getImages(), false, false);

      ODMProcessingTask reloaded = reload(task);
      reloaded.appLock();
      reloaded.setOdmOutput("ODM output");
      reloaded.apply();

      JSONObject object = reload(task).toJSON();

      // The output is read through the run rather than sent with the task
      Assert.assertEquals(ODMRun.getForTask(task.getOid()).getOid(), object.getString("odmRunId"));
      Assert.assertFalse(object.has("odmOutput"));
    });
  }

  @Test
  public void testToJSONWithoutRun() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ODMProcessingTask task = createTask(null);

      JSONObject object = task.toJSON();

      Assert.assertFalse(object.has("odmRunId"));
      Assert.assertFalse(object.has("odmOutput"));
      Assert.assertFalse(object.has("runtimeEstimate"));

      task.appLock();
      task.setOdmOutput("ODM output");
      task.setRuntimeEstimateJson(new JSONObject().put("minutes", 42).toString());
      task.apply();

      object = reload(task).toJSON();

      Assert.assertEquals("ODM output", object.getString("odmOutput"));
      Assert.assertEquals(42, object.getJSONObject("runtimeEstimate").getInt("minutes"));
    });
  }

  /*
   * Other methods
   */

  @Test
  @Request
  public void testWriteODMtoS3DoesNothing()
  {
    createTask(null).writeODMtoS3(new JSONArray(List.of("output")));

    verifyNoInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testGetByUploadId()
  {
    ODMProcessingTask task = createTask(null);

    Assert.assertEquals(task.getOid(), ODMProcessingTask.getByUploadId(task.getUploadId()).getOid());
    Assert.assertNull(ODMProcessingTask.getByUploadId(UUID.randomUUID().toString()));
  }
}
