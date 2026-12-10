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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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

import com.runwaysdk.resource.ArchiveFileResource;
import com.runwaysdk.resource.FileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.InvalidZipException;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import net.geoprism.GeoprismUser;

/**
 * Tests {@link FileUploadProcessor}, which uploads a file, or every file in an
 * archive, to the S3 folder of an upload target and creates a document for
 * each one. S3 is the mocked RemoteFileService, so the tests check which keys
 * were uploaded.
 *
 * With a configuration, the geo location and ground control point files in an
 * archive are held back until {@link PostUploadValidationProcessor} has
 * checked them against the uploaded images. The Fishbed collection's sensor
 * has no geologger, so that validation does nothing unless a test includes a
 * ground control point file.
 */
public class FileUploadProcessorTest extends Area51DataTest
{
  @Rule
  public TemporaryFolder temp = new TemporaryFolder();

  private Collection     collection;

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
   * Single files
   */

  @Test
  public void testUploadFile() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.ORTHO);
      Product product = getProduct();
      File file = writeFile("ortho.tif");

      List<String> results = new FileUploadProcessor().process(task, new FileResource(file), collection, ImageryComponent.ORTHO, product, null);

      Assert.assertEquals(List.of("ortho.tif"), results);

      verify(remoteFileService).uploadFile(eq(file), eq(collection.getS3location(product, ImageryComponent.ORTHO) + "ortho.tif"), any());

      Assert.assertTrue(getDocumentNames().contains("ortho.tif"));
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  @Test
  public void testUnknownUploadTarget() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      try
      {
        new FileUploadProcessor().process(task, new FileResource(writeFile("a.jpg")), collection, "unknown", null, null);

        Assert.fail("Expected an UnsupportedOperationException");
      }
      catch (UnsupportedOperationException e)
      {
        Assert.assertEquals("Unknown upload target [unknown]", e.getMessage());
      }

      verify(remoteFileService, never()).uploadFile(any(), anyString(), any());
    });
  }

  @Test
  public void testInvalidNameIsSkipped() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      List<String> results = new FileUploadProcessor().process(task, new FileResource(writeFile("a b.jpg")), collection, ImageryComponent.RAW, null, null);

      Assert.assertTrue(results.isEmpty());

      verify(remoteFileService, never()).uploadFile(any(), anyString(), any());
      Assert.assertFalse(getDocumentNames().contains("a b.jpg"));
    });
  }

  /*
   * Archives
   */

  @Test
  public void testUploadArchive() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("a.jpg", "image");
      entries.put("inner/b.jpg", "image");
      entries.put("video.mp4", "video");

      List<String> results = new FileUploadProcessor().process(task, createArchive(entries), collection, ImageryComponent.RAW, null, null);

      Assert.assertEquals(List.of("a.jpg", "b.jpg", "video.mp4"), results.stream().sorted().collect(Collectors.toList()));

      // Inner directories are flattened, and a video in a raw upload goes to
      // the video folder
      String raw = collection.getS3location(null, ImageryComponent.RAW);
      String video = collection.getS3location(null, ImageryComponent.VIDEO);

      verify(remoteFileService).uploadFile(any(), eq(raw + "a.jpg"), any());
      verify(remoteFileService).uploadFile(any(), eq(raw + "b.jpg"), any());
      verify(remoteFileService).uploadFile(any(), eq(video + "video.mp4"), any());

      List<String> documents = getDocumentNames();

      Assert.assertTrue(documents.toString(), documents.containsAll(List.of("a.jpg", "b.jpg", "video.mp4")));
    });
  }

  @Test
  public void testVideoOutsideRawIsNotMoved() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.VIDEO);

      new FileUploadProcessor().process(task, createArchive(Map.of("video.mp4", "video")), collection, ImageryComponent.VIDEO, null, null);

      verify(remoteFileService).uploadFile(any(), eq(collection.getS3location(null, ImageryComponent.VIDEO) + "video.mp4"), any());
    });
  }

  @Test
  public void testFailedUploadIsSkipped() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      String raw = collection.getS3location(null, ImageryComponent.RAW);

      doThrow(new RuntimeException("S3 is unavailable")).when(remoteFileService).uploadFile(any(), eq(raw + "a.jpg"), any());

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("a.jpg", "image");
      entries.put("b.jpg", "image");

      List<String> results = new FileUploadProcessor().process(task, createArchive(entries), collection, ImageryComponent.RAW, null, null);

      // The other file is still uploaded, and the failure is reported on the
      // task
      Assert.assertEquals(List.of("b.jpg"), results);
      Assert.assertFalse(getDocumentNames().contains("a.jpg"));
      Assert.assertEquals(1, getActions(task, TaskActionType.ERROR).size());
    });
  }

  @Test
  public void testCorruptArchive() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      File zip = temp.newFile("corrupt.zip");
      Files.write(zip.toPath(), "not a zip".getBytes(StandardCharsets.UTF_8));

      try
      {
        new FileUploadProcessor().process(task, new ArchiveFileResource(new FileResource(zip)), collection, ImageryComponent.RAW, null, null);

        Assert.fail("Expected an InvalidZipException");
      }
      catch (InvalidZipException e)
      {
        // Expected
      }

      verify(remoteFileService, never()).uploadFile(any(), anyString(), any());
      Assert.assertEquals(1, getActions(task, TaskActionType.ERROR).size());
    });
  }

  /*
   * Geo location and ground control point files
   */

  @Test
  public void testGeoAndGcpFilesAreUploadedLast() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put(Product.GCP_FILE, "EPSG:4326\n-92.5 47.6 589.3 100 200 a.jpg");
      entries.put(Product.GEO_LOCATION_FILE, "EPSG:4326\na.jpg -92.5 47.6 589.3");
      entries.put("a.jpg", "image");

      List<String> results = new FileUploadProcessor().process(task, createArchive(entries), collection, ImageryComponent.RAW, null, new ODMProcessConfiguration("test"));

      Assert.assertEquals(List.of("a.jpg", Product.GEO_LOCATION_FILE, Product.GCP_FILE), results);

      String raw = collection.getS3location(null, ImageryComponent.RAW);

      verify(remoteFileService).uploadFile(any(), eq(raw + Product.GEO_LOCATION_FILE), any());
      verify(remoteFileService).uploadFile(any(), eq(raw + Product.GCP_FILE), any());
    });
  }

  @Test
  public void testFailedValidationKeepsGeoAndGcpFiles() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      // The ground control point file is included, but references an image
      // which doesn't exist
      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setIncludeGroundControlPointFile(true);

      Map<String, String> entries = new LinkedHashMap<>();
      entries.put("a.jpg", "image");
      entries.put(Product.GEO_LOCATION_FILE, "EPSG:4326\na.jpg -92.5 47.6 589.3");
      entries.put(Product.GCP_FILE, "EPSG:4326\n-92.5 47.6 589.3 100 200 c.jpg");

      try
      {
        new FileUploadProcessor().process(task, createArchive(entries), collection, ImageryComponent.RAW, null, configuration);

        Assert.fail("Expected a validation exception");
      }
      catch (RuntimeException e)
      {
        // Expected
      }

      // The images were already uploaded, but not the files which failed
      // validation
      String raw = collection.getS3location(null, ImageryComponent.RAW);

      verify(remoteFileService).uploadFile(any(), eq(raw + "a.jpg"), any());
      verify(remoteFileService, never()).uploadFile(any(), eq(raw + Product.GEO_LOCATION_FILE), any());
      verify(remoteFileService, never()).uploadFile(any(), eq(raw + Product.GCP_FILE), any());
    });
  }

  @Test
  public void testMissingGcpFileFailsValidation() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setIncludeGroundControlPointFile(true);

      try
      {
        new FileUploadProcessor().process(task, createArchive(Map.of("a.jpg", "image")), collection, ImageryComponent.RAW, null, configuration);

        Assert.fail("Expected a GenericException");
      }
      catch (GenericException e)
      {
        Assert.assertTrue(e.getUserMessage(), e.getUserMessage().startsWith("Could not find the specified ground control point file"));
      }
    });
  }

  @Test
  public void testSingleFileIsNotValidated() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      // Would fail validation for a missing ground control point file, but
      // only archives are validated
      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setIncludeGroundControlPointFile(true);

      List<String> results = new FileUploadProcessor().process(task, new FileResource(writeFile("a.jpg")), collection, ImageryComponent.RAW, null, configuration);

      Assert.assertEquals(List.of("a.jpg"), results);
    });
  }

  /*
   * Helpers
   */

  private WorkflowTask createTask(String uploadTarget)
  {
    WorkflowTask task = (WorkflowTask) collection.createWorkflowTask(UUID.randomUUID().toString(), uploadTarget);
    task.setGeoprismUser(GeoprismUser.getByUsername(Area51DataSet.ADMIN_USER_NAME));
    task.setStatus(WorkflowTaskStatus.PROCESSING.toString());
    task.setMessage("100% complete");
    task.apply();

    return task;
  }

  private static Product getProduct()
  {
    return Product.find(Area51DataSet.COLLECTION_FISHBED.getServerObject(), Area51DataSet.PRODUCT.getProductName());
  }

  private File writeFile(String name) throws IOException
  {
    File file = new File(temp.newFolder(), name);

    Files.write(file.toPath(), "test".getBytes(StandardCharsets.UTF_8));

    return file;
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

  private List<String> getDocumentNames()
  {
    return Collection.get(collection.getOid()).getDocuments().stream().map(DocumentIF::getName).collect(Collectors.toList());
  }

  private static List<String> getActions(WorkflowTask task, TaskActionType type)
  {
    return WorkflowTask.get(task.getOid()).getActions().stream() //
        .filter(action -> type.getType().equals(action.getActionType())) //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }
}
