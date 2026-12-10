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
package gov.geoplatform.uasdm.processing.geolocation;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import net.geoprism.GeoprismUser;

/**
 * Tests {@link ODMGeoLocationProcessConverter}, which rewrites a geo location
 * file right before it is sent to ODM so the image names match the case of
 * the images in the collection. Problems are reported as actions on the task,
 * but the converted file is always returned.
 */
public class ODMGeoLocationProcessConverterTest extends Area51DataTest
{
  private static final String HEADER = "EPSG:4326";

  @Rule
  public TemporaryFolder      temp   = new TemporaryFolder();

  private Collection          collection;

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

  @Test
  public void testValidFile() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "a.jpg -92.5 47.6 589.3", "b.jpg -92.6 47.7 590.1 1 2 3 4.5 5 6");

      List<String> lines = convert(Set.of("a.jpg", "b.jpg"), geo, task);

      Assert.assertEquals(List.of(HEADER, "a.jpg -92.5 47.6 589.3", "b.jpg -92.6 47.7 590.1 1 2 3 4.5 5 6"), lines);
      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testNamesMatchCollectionCase() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "dsc001.jpg -92.5 47.6 589.3", "DSC002.JPG -92.6 47.7 590.1");

      List<String> lines = convert(Set.of("DSC001.JPG", "dsc002.jpg"), geo, task);

      Assert.assertEquals(List.of(HEADER, "DSC001.JPG -92.5 47.6 589.3", "dsc002.jpg -92.6 47.7 590.1"), lines);
      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testNamesDifferingOnlyByCase() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "a.jpg -92.5 47.6 589.3");

      // Doesn't fail on the duplicate lowercase name
      List<String> lines = convert(new TreeSet<>(Set.of("A.JPG", "a.jpg")), geo, task);

      Assert.assertEquals(2, lines.size());
      Assert.assertTrue(lines.get(1), lines.get(1).equalsIgnoreCase("a.jpg -92.5 47.6 589.3"));
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  @Test
  public void testWhitespaceIsNormalized() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "  a.jpg\t-92.5   47.6\t\t589.3  ");

      List<String> lines = convert(Set.of("a.jpg"), geo, task);

      Assert.assertEquals(List.of(HEADER, "a.jpg -92.5 47.6 589.3"), lines);
    });
  }

  @Test
  public void testUnknownImageWarns() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "a.jpg -92.5 47.6 589.3", "Other.JPG -92.6 47.7 590.1");

      List<String> lines = convert(Set.of("a.jpg"), geo, task);

      // The line is kept as it was
      Assert.assertEquals(List.of(HEADER, "a.jpg -92.5 47.6 589.3", "Other.JPG -92.6 47.7 590.1"), lines);

      Assert.assertEquals(List.of("Geo-location file line [3] references image [Other.JPG] but it does not exist in the collection."), getActions(task, TaskActionType.WARNING));
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  @Test
  public void testUnreferencedImageIsAWarning() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "a.jpg -92.5 47.6 589.3");

      // The file is still converted
      List<String> lines = convert(Set.of("a.jpg", "B.jpg"), geo, task);

      Assert.assertEquals(List.of(HEADER, "a.jpg -92.5 47.6 589.3"), lines);
      Assert.assertEquals(List.of("Image [B.jpg] exists in the collection but is not referenced in the geo-location file."), getActions(task, TaskActionType.WARNING));
    });
  }

  @Test
  public void testNonNumericValuesAreErrors() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, //
          "a.jpg west 47.6 589.3", //
          "b.jpg -92.6 north 590.1", //
          "c.jpg -92.7 47.8 high", //
          "d.jpg -92.8 47.9 591.0 1 2 3 4 5 6 ignored");

      try
      {
        convert(Set.of("a.jpg", "b.jpg", "c.jpg", "d.jpg"), geo, task);

        Assert.fail("Expected a GenericException");
      }
      catch (GenericException e)
      {
        Assert.assertTrue(e.getUserMessage(), e.getUserMessage().startsWith("Geo-location file is invalid and cannot be sent to ODM."));
      }

      // Every invalid value is reported before the exception is thrown.
      // Values past the ninth column aren't checked
      Assert.assertEquals(List.of( //
          "Geo-location file line [2] contains a non-numeric longitude.", //
          "Geo-location file line [3] contains a non-numeric latitude.", //
          "Geo-location file line [4] contains a non-numeric value."), getActions(task, TaskActionType.ERROR).stream().sorted().collect(Collectors.toList()));
    });
  }

  @Test
  public void testHeaderIsKept() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      // Any line with an EPSG code is copied as it is
      ApplicationFileResource geo = geoFile("epsg:32615 ", "a.jpg 500000 5270000 589.3");

      List<String> lines = convert(Set.of("a.jpg"), geo, task);

      Assert.assertEquals(List.of("epsg:32615 ", "a.jpg 500000 5270000 589.3"), lines);
      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  @Test
  public void testOriginalFileIsUnchanged() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource geo = geoFile(HEADER, "A.JPG\t-92.5\t47.6\t589.3");
      List<String> original = Files.readAllLines(geo.getUnderlyingFile().toPath());

      ApplicationFileResource converted = ODMGeoLocationProcessConverter.convert(Set.of("a.jpg"), geo, task);

      try
      {
        // The converted file is a new file with the same name
        Assert.assertEquals(Product.GEO_LOCATION_FILE, converted.getName());
        Assert.assertNotEquals(geo.getUnderlyingFile(), converted.getUnderlyingFile());
        Assert.assertEquals(original, Files.readAllLines(geo.getUnderlyingFile().toPath()));
      }
      finally
      {
        converted.delete();
      }
    });
  }

  @Test
  public void testMissingFile() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      ApplicationFileResource missing = new FileResource(new File(temp.getRoot(), Product.GEO_LOCATION_FILE));

      try
      {
        ODMGeoLocationProcessConverter.convert(Set.of("a.jpg"), missing, task);

        Assert.fail("Expected an exception for a missing file");
      }
      catch (RuntimeException e)
      {
        // Expected
      }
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

  private ApplicationFileResource geoFile(String... lines) throws IOException
  {
    File file = new File(temp.newFolder(), Product.GEO_LOCATION_FILE);

    Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));

    return new FileResource(file);
  }

  /**
   * Converts the file and returns the lines of the converted file
   */
  private static List<String> convert(Set<String> imageNames, ApplicationFileResource geo, WorkflowTask task) throws IOException
  {
    ApplicationFileResource converted = ODMGeoLocationProcessConverter.convert(imageNames, geo, task);

    try
    {
      return Files.readAllLines(converted.getUnderlyingFile().toPath());
    }
    finally
    {
      converted.delete();
    }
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
