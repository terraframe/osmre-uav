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
package gov.geoplatform.uasdm.processing.raw;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.runwaysdk.resource.ApplicationFileResource;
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
import gov.geoplatform.uasdm.graph.CollectionMetadata;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.graph.Sensor;
import gov.geoplatform.uasdm.lidar.LidarProcessConfiguration;
import gov.geoplatform.uasdm.mock.MockRemoteFileObject;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.odm.GeoLocationFileMissingException;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;
import gov.geoplatform.uasdm.processing.gcp.GroundControlPointFileInvalidFormatException;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationFileInvalidFormatException;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.view.SiteObject;
import gov.geoplatform.uasdm.view.SiteObjectsResultSet;
import net.geoprism.GeoprismUser;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Tests {@link PostUploadValidationProcessor}, which checks the geo location
 * and ground control point files of a raw upload against the images in the
 * collection, after the images have been sent to S3.
 *
 * The images in the collection come from the mocked S3 service, stubbed per
 * test with the raw folder's listing. A geo location file which isn't in the
 * upload is downloaded from S3: the tests stub that download to return a file,
 * or to throw an S3Exception when the file doesn't exist.
 *
 * The geo location file is only checked when the collection's sensor has a
 * geologger, so tests which need one turn it on for the Fishbed collection's
 * sensor, and tearDown turns it off again.
 */
public class PostUploadValidationProcessorTest extends Area51DataTest
{
  private static final String           GEO_HEADER = "EPSG:4326";

  @Rule
  public TemporaryFolder                temp       = new TemporaryFolder();

  private PostUploadValidationProcessor processor;

  private Collection                    collection;

  @Override
  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    testData.logIn();

    this.collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    this.processor = new PostUploadValidationProcessor();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    setGeologger(false);

    testData.logOut();

    testData.tearDownInstanceData();
  }

  /*
   * When nothing is validated
   */

  @Test
  public void testNothingToValidate() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask();
      ArchiveFileResource archive = createArchive(images("a.jpg"));

      // No geologger and no ground control point file
      processor.validate(null, null, archive, task, new ODMProcessConfiguration("test"));

      verify(remoteFileService, never()).getSiteObjects(any(), any(), any(), any(), any());
      verify(remoteFileService, never()).download(anyString());

      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  @Test
  public void testLidarIsNotValidated() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);

      WorkflowTask task = createTask();
      ArchiveFileResource archive = createArchive(Map.of("cloud.laz", text("test")));

      processor.validate(null, null, archive, task, new LidarProcessConfiguration("test"));

      verify(remoteFileService, never()).getSiteObjects(any(), any(), any(), any(), any());
      verify(remoteFileService, never()).download(anyString());

      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  /*
   * Geo location file
   */

  @Test
  public void testMissingGeoLocationFileWarns() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("a.jpg");
      stubNoRemoteGeoLocationFile();

      WorkflowTask task = createTask();

      processor.validate(null, null, createArchive(images("a.jpg")), task, new ODMProcessConfiguration("test"));

      List<String> warnings = getActions(task, TaskActionType.WARNING);

      Assert.assertEquals(1, warnings.size());
      Assert.assertTrue(warnings.get(0), warnings.get(0).startsWith("Your collection references a sensor which generates a geo location (geologger) file"));
    });
  }

  @Test
  public void testMissingIncludedGeoLocationFileFails() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("a.jpg");
      stubNoRemoteGeoLocationFile();

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setIncludeGeoLocationFile(true);
      configuration.setGeoLocationFileName("locations.txt");

      try
      {
        processor.validate(null, null, createArchive(images("a.jpg")), createTask(), configuration);

        Assert.fail("Expected a GeoLocationFileMissingException");
      }
      catch (GeoLocationFileMissingException e)
      {
        Assert.assertEquals("Could not find a geo location file with name [locations.txt].", e.getMessage());
      }
    });
  }

  @Test
  public void testValidGeoLocationFile() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("a.jpg", "b.jpg");

      WorkflowTask task = createTask();
      ApplicationFileResource geo = geoFile(GEO_HEADER, "a.jpg -92.5 47.6 589.3", "b.jpg -92.6 47.7 590.1");

      processor.validate(geo, null, createArchive(images("a.jpg", "b.jpg")), task, new ODMProcessConfiguration("test"));

      // The file in the upload is used, so nothing is downloaded
      verify(remoteFileService, never()).download(anyString());

      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testGeoLocationFileImageMismatchWarns() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("a.jpg", "b.jpg");

      WorkflowTask task = createTask();

      // References an image which doesn't exist, and doesn't reference b.jpg
      ApplicationFileResource geo = geoFile(GEO_HEADER, "a.jpg -92.5 47.6 589.3", "c.jpg -92.6 47.7 590.1");

      processor.validate(geo, null, createArchive(images("a.jpg", "b.jpg")), task, new ODMProcessConfiguration("test"));

      List<String> warnings = getActions(task, TaskActionType.WARNING);

      Assert.assertEquals(warnings.toString(), 2, warnings.size());
      Assert.assertTrue(warnings.toString(), warnings.stream().anyMatch(w -> w.contains("[c.jpg]")));
      Assert.assertTrue(warnings.toString(), warnings.stream().anyMatch(w -> w.contains("reference to b.jpg")));
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  @Test
  public void testInvalidGeoLocationFileFails() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("a.jpg");

      WorkflowTask task = createTask();
      ApplicationFileResource geo = geoFile("EPSG:3857", "a.jpg -92.5 47.6 589.3");

      try
      {
        processor.validate(geo, null, createArchive(images("a.jpg")), task, new ODMProcessConfiguration("test"));

        Assert.fail("Expected a GeoLocationFileInvalidFormatException");
      }
      catch (GeoLocationFileInvalidFormatException e)
      {
        // Expected
      }

      Assert.assertEquals(List.of("First line must be 'EPSG:4326'"), getActions(task, TaskActionType.ERROR));
    });
  }

  @Test
  public void testGeoLocationFileIsDownloaded() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("a.jpg", "b.jpg");

      // A partial upload: the geo location file is already in S3
      File remote = writeFile("remote_geo.txt", String.join("\n", GEO_HEADER, "a.jpg -92.5 47.6 589.3"));

      doReturn(new MockRemoteFileObject(remote)).when(remoteFileService).download(endsWith(ImageryComponent.RAW + "/" + Product.GEO_LOCATION_FILE));

      WorkflowTask task = createTask();

      processor.validate(null, null, createArchive(images("b.jpg")), task, new ODMProcessConfiguration("test"));

      // The downloaded file was validated: it doesn't reference b.jpg
      List<String> warnings = getActions(task, TaskActionType.WARNING);

      Assert.assertEquals(warnings.toString(), 1, warnings.size());
      Assert.assertTrue(warnings.toString(), warnings.get(0).contains("reference to b.jpg"));
    });
  }

  @Test
  public void testUnsupportedFilesAndThumbnailsAreIgnored() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);

      List<SiteObject> objects = new ArrayList<>();
      objects.add(siteObject("a.jpg", ImageryComponent.RAW + "/a.jpg"));
      objects.add(siteObject("notes.txt", ImageryComponent.RAW + "/notes.txt"));
      objects.add(siteObject("b.jpg", ImageryComponent.RAW + "/thumbnails/b.jpg"));
      stubRawObjects(objects);

      WorkflowTask task = createTask();
      ApplicationFileResource geo = geoFile(GEO_HEADER, "a.jpg -92.5 47.6 589.3");

      processor.validate(geo, null, createArchive(images("a.jpg")), task, new ODMProcessConfiguration("test"));

      // Neither notes.txt nor the thumbnail need a location
      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testNoImagesSkipsGeoLocationValidation() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);

      WorkflowTask task = createTask();

      // Would fail validation, but there are no images in the upload or in
      // the raw folder in S3
      ApplicationFileResource geo = geoFile("EPSG:3857", "a.jpg -92.5 47.6 589.3");

      processor.validate(geo, null, createArchive(Map.of(Product.GEO_LOCATION_FILE, text(GEO_HEADER))), task, new ODMProcessConfiguration("test"));

      Assert.assertTrue(getActions(task).isEmpty());
    });
  }

  @Test
  public void testArchiveImagesAreMergedWithRemoteImages() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);

      // b.jpg is only in the upload, not in the S3 listing
      stubRawImages("a.jpg");

      WorkflowTask task = createTask();
      ApplicationFileResource geo = geoFile(GEO_HEADER, "a.jpg -92.5 47.6 589.3");

      Map<String, byte[]> entries = images("b.jpg");
      entries.put(Product.GEO_LOCATION_FILE, text(GEO_HEADER));

      processor.validate(geo, null, createArchive(entries), task, new ODMProcessConfiguration("test"));

      // The geo location file itself isn't an image which needs a location
      List<String> warnings = getActions(task, TaskActionType.WARNING);

      Assert.assertEquals(warnings.toString(), 1, warnings.size());
      Assert.assertTrue(warnings.toString(), warnings.get(0).contains("reference to b.jpg"));
    });
  }

  @Test
  public void testCollectionWithoutSensor() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      CollectionMetadata metadata = collection.getMetadata().orElseThrow();
      metadata.setSensor(null);
      metadata.apply();

      stubRawImages("a.jpg");

      WorkflowTask task = createTask();

      // Without a sensor there's no geologger, so only the ground control
      // point file is validated
      processor.validate(null, null, createArchive(images("a.jpg")), task, new ODMProcessConfiguration("test"));
      processor.validate(null, gcpFile(GEO_HEADER, "-92.5 47.6 589.3 100 200 a.jpg"), createArchive(images("a.jpg")), task, gcpConfiguration());

      verify(remoteFileService, never()).download(anyString());
      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testRX1R2GeoLocationFileIsConverted() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      setGeologger(true);
      stubRawImages("DSC00001.jpg", "DSC00002.jpg");

      File file = writeFile(Product.GEO_LOCATION_FILE, String.join("\n", //
          "DSC00001.jpg,47.6537057,-092.5672988,0589.32", //
          "DSC00002.jpg,47.6536865,-092.5673293,0589.45"));

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setGeoLocationFormat(FileFormat.RX1R2);

      WorkflowTask task = createTask();

      processor.validate(new FileResource(file), null, createArchive(images("DSC00001.jpg", "DSC00002.jpg")), task, configuration);

      // The file is rewritten in place in the ODM format
      Assert.assertEquals(List.of( //
          GEO_HEADER, //
          "DSC00001.jpg\t-92.5672988\t47.6537057\t589.32", //
          "DSC00002.jpg\t-92.5673293\t47.6536865\t589.45"), Files.readAllLines(file.toPath()));

      Assert.assertEquals(FileFormat.ODM, configuration.getGeoLocationFormat());
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  /*
   * Ground control point file
   */

  @Test
  public void testValidGroundControlPointFile() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubRawImages("a.jpg");

      WorkflowTask task = createTask();
      ApplicationFileResource gcp = gcpFile(GEO_HEADER, "-92.5 47.6 589.3 100 200 a.jpg");

      processor.validate(null, gcp, createArchive(images("a.jpg")), task, gcpConfiguration());

      Assert.assertTrue(getActions(task).toString(), getActions(task).isEmpty());
    });
  }

  @Test
  public void testMissingGroundControlPointFileFails() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubRawImages("a.jpg");

      try
      {
        processor.validate(null, null, createArchive(images("a.jpg")), createTask(), gcpConfiguration());

        Assert.fail("Expected a GenericException");
      }
      catch (GenericException e)
      {
        Assert.assertTrue(e.getUserMessage(), e.getUserMessage().startsWith("Could not find the specified ground control point file [control.txt]"));
      }
    });
  }

  @Test
  public void testGroundControlPointFileWithUnknownImageFails() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubRawImages("a.jpg");

      WorkflowTask task = createTask();
      ApplicationFileResource gcp = gcpFile(GEO_HEADER, "-92.5 47.6 589.3 100 200 c.jpg");

      try
      {
        processor.validate(null, gcp, createArchive(images("a.jpg")), task, gcpConfiguration());

        Assert.fail("Expected a GroundControlPointFileInvalidFormatException");
      }
      catch (GroundControlPointFileInvalidFormatException e)
      {
        // Expected
      }

      Assert.assertEquals(List.of("Line [2] references an image which does not exist. Image names must match exactly and are case sensitive."), getActions(task, TaskActionType.ERROR));
    });
  }

  /*
   * findGlf
   */

  @Test
  public void testFindGlf() throws Exception
  {
    Map<String, byte[]> entries = images("a.jpg");
    entries.put("inner/" + Product.GEO_LOCATION_FILE, text(GEO_HEADER));

    ArchiveFileResource archive = createArchive(entries);

    try
    {
      ApplicationFileResource glf = processor.findGlf(archive);

      Assert.assertNotNull(glf);
      Assert.assertEquals(Product.GEO_LOCATION_FILE, glf.getName());
      Assert.assertNull(processor.findGlf(createArchive(images("a.jpg"))));
    }
    finally
    {
      archive.delete();
    }
  }

  /*
   * Helpers
   */

  private void setGeologger(boolean hasGeologger)
  {
    Sensor sensor = Area51DataSet.SENSOR.getServerObject();
    sensor.setHasGeologger(hasGeologger);
    sensor.apply();
  }

  private WorkflowTask createTask()
  {
    WorkflowTask task = (WorkflowTask) collection.createWorkflowTask(UUID.randomUUID().toString(), ImageryComponent.RAW);
    task.setGeoprismUser(GeoprismUser.getByUsername(Area51DataSet.ADMIN_USER_NAME));
    task.setStatus(WorkflowTaskStatus.PROCESSING.toString());
    task.setMessage("100% complete");
    task.apply();

    return task;
  }

  private static ODMProcessConfiguration gcpConfiguration()
  {
    ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
    configuration.setIncludeGroundControlPointFile(true);
    configuration.setGroundControlPointFileName("control.txt");

    return configuration;
  }

  private void stubRawImages(String... names)
  {
    List<SiteObject> objects = new ArrayList<>();

    for (String name : names)
    {
      objects.add(siteObject(name, ImageryComponent.RAW + "/" + name));
    }

    stubRawObjects(objects);
  }

  private void stubRawObjects(List<SiteObject> objects)
  {
    SiteObjectsResultSet resultSet = new SiteObjectsResultSet(objects.size(), 1L, 10L, objects, ImageryComponent.RAW);

    doReturn(resultSet).when(remoteFileService).getSiteObjects(any(), eq(ImageryComponent.RAW), any(), any(), any());
  }

  private void stubNoRemoteGeoLocationFile()
  {
    doThrow(S3Exception.builder().message("The specified key does not exist.").statusCode(404).build()).when(remoteFileService).download(endsWith(ImageryComponent.RAW + "/" + Product.GEO_LOCATION_FILE));
  }

  private SiteObject siteObject(String name, String key)
  {
    SiteObject object = new SiteObject();
    object.setName(name);
    object.setKey(collection.getS3location() + key);
    object.setComponentId(collection.getOid());
    object.setType(SiteObject.OBJECT);

    return object;
  }

  private ApplicationFileResource geoFile(String... lines) throws IOException
  {
    return new FileResource(writeFile(Product.GEO_LOCATION_FILE, String.join("\n", lines)));
  }

  private ApplicationFileResource gcpFile(String... lines) throws IOException
  {
    return new FileResource(writeFile(Product.GCP_FILE, String.join("\n", lines)));
  }

  private File writeFile(String name, String content) throws IOException
  {
    File file = new File(temp.newFolder(), name);

    Files.write(file.toPath(), text(content));

    return file;
  }

  private ArchiveFileResource createArchive(Map<String, byte[]> entries) throws IOException
  {
    File zip = temp.newFile(UUID.randomUUID().toString() + ".zip");

    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip)))
    {
      for (Map.Entry<String, byte[]> entry : entries.entrySet())
      {
        out.putNextEntry(new ZipEntry(entry.getKey()));
        out.write(entry.getValue());
        out.closeEntry();
      }
    }

    return new ArchiveFileResource(new FileResource(zip));
  }

  /**
   * Entries for an archive of images. Their content is never read.
   */
  private static Map<String, byte[]> images(String... names)
  {
    Map<String, byte[]> entries = new LinkedHashMap<>();

    for (String name : names)
    {
      entries.put(name, text("image"));
    }

    return entries;
  }

  private static byte[] text(String content)
  {
    return content.getBytes(StandardCharsets.UTF_8);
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
