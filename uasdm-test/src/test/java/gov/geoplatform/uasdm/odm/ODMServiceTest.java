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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.commons.io.IOUtils;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import com.runwaysdk.resource.ApplicationResource;
import com.runwaysdk.resource.ArchiveFileResource;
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
import gov.geoplatform.uasdm.mock.MockODMResponse;
import gov.geoplatform.uasdm.mock.MockResponse;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import net.geoprism.GeoprismUser;

/**
 * Tests {@link ODMService#taskNew}, which sends the images and geo location
 * file of an archive to ODM.
 *
 * The test context's ODMService is a mock, so these tests spy on a real
 * ODMService instead, and stub the HTTP calls of the init / upload / commit
 * paradigm. The stubbed upload records the name and content of every file
 * which would be sent to ODM.
 *
 * ODM matches the images to the geo location file by name, so the names in
 * the geo location file which is sent must be identical to the names of the
 * images which are sent, even when the case in the uploaded files differs.
 */
public class ODMServiceTest extends Area51DataTest
{
  private static final String       UUID_ODM = "odm-task-uuid";

  private static final String       HEADER   = "EPSG:4326";

  @Rule
  public TemporaryFolder            temp     = new TemporaryFolder();

  private Collection                collection;

  private ODMService                service;

  /**
   * Content of each file sent to ODM, by name, in the order they were sent
   */
  private final Map<String, String> uploads  = new LinkedHashMap<>();

  @Override
  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    testData.logIn();

    this.collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    this.service = Mockito.spy(new ODMService());

    doReturn(new HttpNewResponse(new MockResponse(), UUID_ODM, null)).when(this.service).taskNewInit(any(), anyInt(), anyBoolean(), any());
    doReturn(new MockODMResponse()).when(this.service).taskNewCommit(anyString());

    doAnswer(invocation -> {
      ApplicationResource resource = invocation.getArgument(1);

      try (InputStream stream = resource.openNewStream())
      {
        this.uploads.put(resource.getName(), IOUtils.toString(stream, StandardCharsets.UTF_8));
      }

      return new MockODMResponse();
    }).when(this.service).taskNewUpload(anyString(), any());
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
  public void testGeoLocationNamesMatchImageNames() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      // The case of every name in the geo location file differs from the
      // image it references
      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("DJI_0001.JPG", "image");
      entries.put("dji_0002.jpg", "image");
      entries.put("Mixed_0003.Jpg", "image");
      entries.put(Product.GEO_LOCATION_FILE, String.join("\n", //
          HEADER, //
          "dji_0001.jpg -92.5 47.6 589.3", //
          "DJI_0002.JPG -92.6 47.7 590.1", //
          "MIXED_0003.JPG -92.7 47.8 591.2"));

      NewResponse response = service.taskNew(createArchive(entries), false, new ODMProcessConfiguration("test"), collection, task);

      Assert.assertEquals(UUID_ODM, response.getUUID());

      verify(service).taskNewInit(eq(collection), eq(3), eq(false), any());
      verify(service).taskNewCommit(UUID_ODM);

      Assert.assertEquals(List.of("DJI_0001.JPG", "Mixed_0003.Jpg", "dji_0002.jpg", Product.GEO_LOCATION_FILE), sorted(uploads.keySet()));

      // Every image is referenced with its exact name
      Assert.assertEquals(List.of( //
          HEADER, //
          "DJI_0001.JPG -92.5 47.6 589.3", //
          "dji_0002.jpg -92.6 47.7 590.1", //
          "Mixed_0003.Jpg -92.7 47.8 591.2"), getGeoLocationLines());

      Assert.assertEquals(getImageNames(), getGeoLocationNames());
      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testIdenticalNamesAreUnchanged() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("DJI_0001.JPG", "image");
      entries.put("DJI_0002.JPG", "image");
      entries.put(Product.GEO_LOCATION_FILE, String.join("\n", //
          HEADER, //
          "DJI_0001.JPG -92.5 47.6 589.3", //
          "DJI_0002.JPG -92.6 47.7 590.1"));

      service.taskNew(createArchive(entries), false, new ODMProcessConfiguration("test"), collection, task);

      Assert.assertEquals(List.of( //
          HEADER, //
          "DJI_0001.JPG -92.5 47.6 589.3", //
          "DJI_0002.JPG -92.6 47.7 590.1"), getGeoLocationLines());

      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testLowercaseArchive() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      // A rerun downloads the collection with every name in lowercase, but
      // the geo location file keeps the names it was uploaded with
      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("dji_0001.jpg", "image");
      entries.put("dji_0002.jpg", "image");
      entries.put(Product.GEO_LOCATION_FILE, String.join("\n", //
          HEADER, //
          "DJI_0001.JPG -92.5 47.6 589.3", //
          "DJI_0002.JPG -92.6 47.7 590.1"));

      service.taskNew(createArchive(entries), false, new ODMProcessConfiguration("test"), collection, task);

      Assert.assertEquals(List.of( //
          HEADER, //
          "dji_0001.jpg -92.5 47.6 589.3", //
          "dji_0002.jpg -92.6 47.7 590.1"), getGeoLocationLines());

      Assert.assertEquals(getImageNames(), getGeoLocationNames());
    });
  }

  @Test
  public void testUnknownAndUnreferencedImages() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("DJI_0001.JPG", "image");
      entries.put("DJI_0002.JPG", "image");
      entries.put(Product.GEO_LOCATION_FILE, String.join("\n", //
          HEADER, //
          "dji_0001.jpg -92.5 47.6 589.3", //
          "dji_0009.jpg -92.6 47.7 590.1"));

      service.taskNew(createArchive(entries), false, new ODMProcessConfiguration("test"), collection, task);

      // The file is still sent, with the unknown image left as it was
      Assert.assertEquals(List.of( //
          HEADER, //
          "DJI_0001.JPG -92.5 47.6 589.3", //
          "dji_0009.jpg -92.6 47.7 590.1"), getGeoLocationLines());

      Assert.assertEquals(List.of( //
          "Geo-location file line [3] references image [dji_0009.jpg] but it does not exist in the collection.", //
          "Image [DJI_0002.JPG] exists in the collection but is not referenced in the geo-location file."), sorted(getActions(task, TaskActionType.WARNING)));
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  @Test
  public void testInvalidGeoLocationFileRemovesTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();
      doReturn(null).when(service).taskRemove(anyString());

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("DJI_0001.JPG", "image");
      entries.put(Product.GEO_LOCATION_FILE, String.join("\n", HEADER, "DJI_0001.JPG west 47.6 589.3"));

      try
      {
        service.taskNew(createArchive(entries), false, new ODMProcessConfiguration("test"), collection, task);

        Assert.fail("Expected a GenericException");
      }
      catch (GenericException e)
      {
        Assert.assertTrue(e.getUserMessage(), e.getUserMessage().startsWith("Geo-location file is invalid and cannot be sent to ODM."));
      }

      // The task created on the ODM server is removed, and the invalid file
      // is never sent
      verify(service).taskRemove(UUID_ODM);
      verify(service, never()).taskNewCommit(anyString());
      Assert.assertFalse(uploads.containsKey(Product.GEO_LOCATION_FILE));

      Assert.assertEquals(List.of("Geo-location file line [2] contains a non-numeric longitude."), getActions(task, TaskActionType.ERROR));
    });
  }

  @Test
  public void testGroundControlPointFileIsSent() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      String gcp = String.join("\n", HEADER, "-92.5 47.6 589.3 100 200 DJI_0001.JPG");

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("DJI_0001.JPG", "image");
      entries.put(Product.GCP_FILE, gcp);

      service.taskNew(createArchive(entries), false, configuration, collection, task);

      // The file is sent as it was uploaded, and isn't counted as an image
      Assert.assertEquals(List.of("DJI_0001.JPG", Product.GCP_FILE), sorted(uploads.keySet()));
      Assert.assertEquals(gcp, uploads.get(Product.GCP_FILE));
      Assert.assertTrue(configuration.isIncludeGroundControlPointFile());

      verify(service).taskNewInit(eq(collection), eq(1), eq(false), any());
      verify(service).taskNewCommit(UUID_ODM);
    });
  }

  @Test
  public void testOnlyImagesAndOdmFilesAreSent() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("DJI_0001.JPG", "image");
      entries.put("inner/DJI_0002.JPG", "image");
      entries.put("notes.txt", "notes");
      entries.put("metadata.xml", "<xml/>");

      service.taskNew(createArchive(entries), false, new ODMProcessConfiguration("test"), collection, task);

      Assert.assertEquals(List.of("DJI_0001.JPG", "DJI_0002.JPG"), sorted(uploads.keySet()));
      verify(service).taskNewInit(eq(collection), eq(2), eq(false), any());
    });
  }

  @Test
  public void testNoImages() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      try
      {
        service.taskNew(createArchive(Map.of("notes.txt", "notes")), false, new ODMProcessConfiguration("test"), collection, task);

        Assert.fail("Expected an EmptyFileSetException");
      }
      catch (EmptyFileSetException e)
      {
        // Expected
      }

      verify(service, never()).taskNewInit(any(), anyInt(), anyBoolean(), any());
      Assert.assertTrue(uploads.isEmpty());
    });
  }

  @Test
  public void testFailedUploadRemovesTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();

      MockResponse error = new MockResponse()
      {
        @Override
        public boolean isError()
        {
          return true;
        }
      };

      doReturn(new HttpODMResponse(error)).when(service).taskNewUpload(anyString(), any());
      doReturn(null).when(service).taskRemove(anyString());

      NewResponse response = service.taskNew(createArchive(Map.of("DJI_0001.JPG", "image")), false, new ODMProcessConfiguration("test"), collection, task);

      Assert.assertTrue(response.getHTTPResponse().isError());

      verify(service).taskRemove(UUID_ODM);
      verify(service, never()).taskNewCommit(anyString());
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

  private ArchiveFileResource createArchive(Map<String, String> entries) throws IOException
  {
    File zip = temp.newFile(UUID.randomUUID().toString() + ".zip");

    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip)))
    {
      for (Map.Entry<String, String> entry : entries.entrySet())
      {
        out.putNextEntry(new ZipEntry(entry.getKey()));
        out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
      }
    }

    return new ArchiveFileResource(new FileResource(zip));
  }

  private List<String> getGeoLocationLines()
  {
    String content = uploads.get(Product.GEO_LOCATION_FILE);

    Assert.assertNotNull("The geo location file was not sent to ODM", content);

    return Arrays.asList(content.split("\\R"));
  }

  /**
   * The image names referenced by the geo location file which was sent
   */
  private List<String> getGeoLocationNames()
  {
    return sorted(getGeoLocationLines().stream().skip(1).map(line -> line.split("\\s+")[0]).collect(Collectors.toList()));
  }

  /**
   * The names of the images which were sent
   */
  private List<String> getImageNames()
  {
    return sorted(uploads.keySet().stream().filter(name -> !name.equals(Product.GEO_LOCATION_FILE)).collect(Collectors.toList()));
  }

  private static List<String> sorted(java.util.Collection<String> values)
  {
    return values.stream().sorted().collect(Collectors.toList());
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
