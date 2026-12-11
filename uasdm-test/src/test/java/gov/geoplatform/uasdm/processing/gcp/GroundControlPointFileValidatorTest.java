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
package gov.geoplatform.uasdm.processing.gcp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.FileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import net.geoprism.GeoprismUser;

/**
 * Tests the static entry points of {@link GroundControlPointFileValidator}:
 * choosing the validator for a file format, and reporting the errors of a
 * file on an upload task. The rules of the ODM format itself are tested by
 * {@link ODMGroundControlPointFileValidatorTest}.
 */
public class GroundControlPointFileValidatorTest extends Area51DataTest
{
  private static final String      HEADER  = "EPSG:4326";

  private static final Set<String> IMAGES  = Set.of("DJI_0001.JPG", "DJI_0002.JPG");

  private static final String      INVALID = "Ground control point file did not match the expected file format. View messages for more information.";

  @Rule
  public TemporaryFolder           temp    = new TemporaryFolder();

  private Collection               collection;

  @Override
  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    testData.logIn();

    this.collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    testData.logOut();

    testData.tearDownInstanceData();
  }

  /*
   * Choosing the validator
   */

  @Test
  public void testValidateOdmFormat() throws Exception
  {
    GroundControlPointValidationResults valid = GroundControlPointFileValidator.validate(FileFormat.ODM, gcpFile(HEADER, "-92.5 47.6 589.3 100 200 DJI_0001.JPG"), IMAGES);

    Assert.assertFalse(valid.hasErrors());

    GroundControlPointValidationResults invalid = GroundControlPointFileValidator.validate(FileFormat.ODM, gcpFile(HEADER, "-92.5 47.6 589.3 100 200 DJI_0009.JPG"), IMAGES);

    Assert.assertTrue(invalid.hasErrors());
    Assert.assertEquals(1, invalid.getErrors().size());
  }

  @Test
  public void testUnsupportedFormat() throws Exception
  {
    ApplicationFileResource file = gcpFile(HEADER);

    try
    {
      GroundControlPointFileValidator.validate(FileFormat.RX1R2, file, IMAGES);

      Assert.fail("Expected an UnsupportedOperationException");
    }
    catch (UnsupportedOperationException e)
    {
      Assert.assertEquals("Invalid format RX1R2", e.getMessage());
    }
  }

  /*
   * Reporting on a task
   */

  @Test
  public void testValidFileOnTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      GroundControlPointFileValidator.validate(FileFormat.ODM, gcpFile(HEADER, "-92.5 47.6 589.3 100 200 DJI_0001.JPG"), IMAGES, task);

      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  @Test
  public void testInvalidFileOnTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource file = gcpFile(HEADER, //
          "west 47.6 589.3 100 200 DJI_0001.JPG", //
          "-92.5 47.6 589.3 100 200 DJI_0009.JPG");

      try
      {
        GroundControlPointFileValidator.validate(FileFormat.ODM, file, IMAGES, task);

        Assert.fail("Expected a GroundControlPointFileInvalidFormatException");
      }
      catch (GroundControlPointFileInvalidFormatException e)
      {
        Assert.assertEquals(INVALID, e.getMessage());
      }

      // Every error is reported on the task, before the exception is thrown
      Assert.assertEquals(List.of( //
          "Line [2] contains a non-numeric longitude.", //
          "Line [3] references an image which does not exist. Image names must match exactly and are case sensitive."), getActions(task, TaskActionType.ERROR).stream().sorted().collect(Collectors.toList()));

      Assert.assertEquals(2, getActions(task).size());
    });
  }

  @Test
  public void testUnsupportedFormatOnTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      try
      {
        GroundControlPointFileValidator.validate(FileFormat.RX1R2, gcpFile(HEADER), IMAGES, task);

        Assert.fail("Expected an UnsupportedOperationException");
      }
      catch (UnsupportedOperationException e)
      {
        // Expected
      }

      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  @Test
  public void testUnreadableFileOnTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource missing = new FileResource(new File(temp.getRoot(), Product.GCP_FILE));

      try
      {
        GroundControlPointFileValidator.validate(FileFormat.ODM, missing, IMAGES, task);

        Assert.fail("Expected a GroundControlPointFileInvalidFormatException");
      }
      catch (GroundControlPointFileInvalidFormatException e)
      {
        Assert.assertTrue(e.getMessage(), e.getMessage().startsWith("Ground control point file did not match the expected file format."));
      }

      // Nothing could be validated, so there's nothing to report
      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  /*
   * Helpers
   */

  private WorkflowTask createTask()
  {
    WorkflowTask task = (WorkflowTask) collection.createWorkflowTask(UUID.randomUUID().toString(), ImageryComponent.RAW);
    task.setGeoprismUser(GeoprismUser.getByUsername(Area51DataSet.ADMIN_USER_NAME));
    task.setStatus(WorkflowTaskStatus.PROCESSING.toString());
    task.setMessage("100% complete");
    task.apply();

    return task;
  }

  private ApplicationFileResource gcpFile(String... lines) throws IOException
  {
    File file = new File(temp.newFolder(), Product.GCP_FILE);

    Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));

    return new FileResource(file);
  }

  private static List<String> getActions(WorkflowTask task)
  {
    return WorkflowTask.get(task.getOid()).getActions().stream() //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }

  private static List<String> getActions(WorkflowTask task, TaskActionType type)
  {
    return WorkflowTask.get(task.getOid()).getActions().stream() //
        .filter(action -> type.getType().equals(action.getActionType())) //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }
}
