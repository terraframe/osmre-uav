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
package gov.geoplatform.uasdm.processing;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.Pair;
import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.ArchiveFileResource;
import com.runwaysdk.resource.FileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.CollectionUploadEvent;
import gov.geoplatform.uasdm.bus.MissingUploadMessage;
import gov.geoplatform.uasdm.bus.MissingUploadMessageQuery;
import gov.geoplatform.uasdm.bus.OrthoProcessingTask;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.CollectionMetadata;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.lidar.LidarProcessConfiguration;
import gov.geoplatform.uasdm.lidar.LidarProcessingTask;
import gov.geoplatform.uasdm.lidar.LidarProcessingTaskQuery;
import gov.geoplatform.uasdm.mock.MockInfoResponse;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.RadiometricCalibration;
import gov.geoplatform.uasdm.odm.ODMProcessingTask;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.util.FileTestUtils;
import net.geoprism.GeoprismUser;

public class CollectionUploadEventTest extends Area51DataTest
{
  private static final String      ORTHO_TIF = "odm_orthophoto_test.tif";

  @Rule
  public TemporaryFolder           temp      = new TemporaryFolder();

  @Autowired
  private ArtifactProcessorFactory factory;

  private Collection               collection;

  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    testData.logIn();

    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }

  @After
  @Request
  public void tearDown()
  {
    testData.logOut();

    testData.tearDownInstanceData();
  }

  /*
   * Uploads without processing, and with artifact processing. These run GDAL.
   */

  @Test
  public void testHandleUploadFinishRaw() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {

      File file = FileTestUtils.createZip(this.getClass().getResource("/raw").toURI());

      final ArchiveFileResource resource = new ArchiveFileResource(new FileResource(file));

      String uploadTarget = ImageryComponent.RAW;

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(uploadTarget, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), uploadTarget, resource, false, new ODMProcessConfiguration("test"));

        // Validate the four images and the video were uploaded, and the
        // collection's size was recalculated
        Mockito.verify(remoteFileService, Mockito.times(5)).uploadFile(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
        Mockito.verify(remoteFileService, Mockito.atLeastOnce()).calculateSize(ArgumentMatchers.any());

        List<DocumentIF> documents = collection.getDocuments();

        Assert.assertEquals(8, documents.size());

        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testHandleUploadFinishOrtho() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {

      Assert.assertEquals(3, collection.getDocuments().size());

      File file = new File(this.getClass().getResource("/odm_orthophoto_test.tif").toURI());

      final FileResource resource = new FileResource(file);

      String uploadTarget = ImageryComponent.ORTHO;

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(uploadTarget, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), uploadTarget, resource, false, new ODMProcessConfiguration("test"));

        // Validate the orthophoto was uploaded, the collection's size was
        // recalculated, and nothing else was sent to S3
        Mockito.verify(remoteFileService).uploadFile(ArgumentMatchers.any(File.class), ArgumentMatchers.endsWith("ortho/odm_orthophoto_test.tif"), ArgumentMatchers.any());
        Mockito.verify(remoteFileService).calculateSize(ArgumentMatchers.any());
        Mockito.verifyNoMoreInteractions(remoteFileService);

        List<DocumentIF> documents = collection.getDocuments();

        Assert.assertEquals(4, documents.size());

        List<String> names = documents.stream().map(doc -> doc.getName()).collect(Collectors.toList());

        Assert.assertTrue(names.contains("odm_orthophoto_test.tif"));

        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testHandleUploadFinishOrthoWithPngProcessing() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {

      File file = new File(this.getClass().getResource("/odm_orthophoto_test.tif").toURI());

      final FileResource resource = new FileResource(file);

      String uploadTarget = ImageryComponent.ORTHO;

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(uploadTarget, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), uploadTarget, resource, true, new ODMProcessConfiguration("test"));

        List<DocumentIF> documents = collection.getDocuments();

        Assert.assertTrue(documents.size() >= 6);

        List<String> names = documents.stream().map(doc -> doc.getName()).collect(Collectors.toList());

        Assert.assertTrue(names.contains("odm_orthophoto_test.tif"));
        Assert.assertTrue(names.contains("odm_orthophoto_test.cog.tif"));
        Assert.assertTrue(names.contains("odm_orthophoto_test.png"));

        OrthoProcessingTask task = OrthoProcessingTask.getByUploadId(event.getUploadId());

        Assert.assertNotNull(task);

        List<Product> products = collection.getProducts();

        Assert.assertEquals(2, products.size());

        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testHandleUploadFinishOrthoWithHillshadeProcessing() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {

      File file = new File(this.getClass().getResource("/odm_orthophoto_test.tif").toURI());

      final FileResource resource = new FileResource(file);

      String uploadTarget = ImageryComponent.DEM;

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(uploadTarget, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), uploadTarget, resource, true, new ODMProcessConfiguration("test"));

        List<DocumentIF> documents = collection.getDocuments();

        Assert.assertTrue(documents.size() >= 5);

        List<String> names = documents.stream().map(doc -> doc.getName()).collect(Collectors.toList());

        Assert.assertTrue(names.contains("odm_orthophoto_test.tif"));
        Assert.assertTrue(names.contains("dsm.cog.tif"));

        OrthoProcessingTask task = OrthoProcessingTask.getByUploadId(event.getUploadId());

        Assert.assertNotNull(task);

        List<Product> products = collection.getProducts();

        Assert.assertEquals(2, products.size());

        assertUploadComplete(pair.getFirst());

        products.stream().forEach(Product::delete);
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testHandleUploadFinishRawWithProcessing_NoProduct() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {

      File file = FileTestUtils.createZip(this.getClass().getResource("/raw").toURI());

      final FileResource resource = new FileResource(file);

      String uploadTarget = ImageryComponent.RAW;

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(uploadTarget, false);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), uploadTarget, resource, true, new ODMProcessConfiguration("test"));

        ODMProcessingTask task = ODMProcessingTask.getByUploadId(event.getUploadId());

        Assert.assertNull(task);

        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /*
   * ODM processing
   */

  /**
   * ODM reports the task as running, so the task processor stops after
   * recording it instead of downloading and post-processing the results.
   */
  private void stubOdmTaskRunning()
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

  @Test
  public void testRawUploadStartsODMProcessing() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      stubOdmTaskRunning();

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), true, configuration);

        assertUploadComplete(pair.getFirst());

        verify(odmService).taskNew(any(ArchiveFileResource.class), eq(false), any(ODMProcessConfiguration.class), any(), any());

        ODMProcessingTask task = ODMProcessingTask.getByUploadId(event.getUploadId());

        try
        {
          Assert.assertNotNull(task);
          Assert.assertEquals(collection.getOid(), task.getComponent());
          Assert.assertEquals(ODMStatus.RUNNING.getLabel(), task.getStatus());
          Assert.assertEquals(Area51DataSet.USER_ADMIN.getServerObject().getOid(), task.getGeoprismUserOid());
          Assert.assertTrue(task.getProcessDem());
          Assert.assertTrue(task.getProcessOrtho());
          Assert.assertTrue(task.getProcessPtcloud());
          Assert.assertEquals(configuration.getProductName(), task.getConfiguration().getProductName());
        }
        finally
        {
          if (task != null)
          {
            ODMProcessingTask.get(task.getOid()).delete();
          }
        }
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /**
   * Makes the collection multispectral by switching its metadata to the
   * multispectral sensor. The test data is set up again before each test.
   */
  private void useMultispectralSensor()
  {
    CollectionMetadata metadata = collection.getMetadata().orElseThrow();
    metadata.setSensor(Area51DataSet.SENSOR_MULTISPECTRAL.getServerObject());
    metadata.apply();

    Assert.assertTrue(CollectionUploadEvent.isMultispectral(Collection.get(collection.getOid())));
  }

  private List<String> runMultispectralUpload(ODMProcessConfiguration configuration) throws Exception
  {
    stubOdmTaskRunning();
    useMultispectralSensor();

    Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

    try
    {
      CollectionUploadEvent event = pair.getSecond();

      event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), true, configuration);

      assertUploadComplete(pair.getFirst());

      // ODM is told the images are multispectral
      verify(odmService).taskNew(any(ArchiveFileResource.class), eq(true), any(ODMProcessConfiguration.class), any(), any());

      ODMProcessingTask task = ODMProcessingTask.getByUploadId(event.getUploadId());

      try
      {
        Assert.assertNotNull(task);
        Assert.assertEquals(ODMStatus.RUNNING.getLabel(), task.getStatus());

        return getActions(task, TaskActionType.WARNING);
      }
      finally
      {
        if (task != null)
        {
          ODMProcessingTask.get(task.getOid()).delete();
        }
      }
    }
    finally
    {
      pair.getSecond().delete();
    }
  }

  @Test
  public void testMultispectralUploadWithoutCalibrationWarns() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");

      Assert.assertEquals(RadiometricCalibration.NONE, configuration.getRadiometricCalibration());

      List<String> warnings = runMultispectralUpload(configuration);

      // Processing still runs, but the user is told the results won't be
      // calibrated
      Assert.assertEquals(warnings.toString(), 1, warnings.size());
      Assert.assertTrue(warnings.get(0), warnings.get(0).startsWith("Your collection was captured with a multispectral sensor"));
    });
  }

  @Test
  public void testMultispectralUploadWithCalibrationDoesNotWarn() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setRadiometricCalibration(RadiometricCalibration.CAMERA);

      Assert.assertTrue(runMultispectralUpload(configuration).isEmpty());
    });
  }

  @Test
  public void testRawUploadOfOnlyVideoDoesNotStartODM() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      File video = new File(this.getClass().getResource("/raw/SampleVideo_1280x720_5mb.mp4").toURI());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, new FileResource(video), true, new ODMProcessConfiguration("test"));

        // ODM needs images, and a video is not one
        assertUploadComplete(pair.getFirst());
        verify(odmService, never()).taskNew(any(), Mockito.anyBoolean(), any(), any(), any());
        Assert.assertNull(ODMProcessingTask.getByUploadId(event.getUploadId()));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testRawUploadWithLockedProductIsRejected() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Product product = getProduct();
      product.setLocked(true);
      product.apply();

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setProductName(product.getProductName());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        GenericException exception = Assert.assertThrows(GenericException.class, () -> {
          event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), true, configuration);
        });

        Assert.assertEquals("The collection can not be processed because its product is locked.", exception.getUserMessage());

        // The files are still uploaded, but not sent to ODM
        assertUploadComplete(pair.getFirst());
        verify(odmService, never()).taskNew(any(), Mockito.anyBoolean(), any(), any(), any());
        Assert.assertNull(ODMProcessingTask.getByUploadId(event.getUploadId()));
      }
      finally
      {
        // A locked product can't be deleted when the test data is torn down
        Product unlocked = getProduct();
        unlocked.setLocked(false);
        unlocked.apply();

        pair.getSecond().delete();
      }
    });
  }

  /*
   * Lidar processing
   */

  private static LidarProcessingTask getLidarTask(String uploadId)
  {
    LidarProcessingTaskQuery query = new LidarProcessingTaskQuery(new QueryFactory());
    query.WHERE(query.getUploadId().EQ(uploadId));

    try (OIterator<? extends LidarProcessingTask> iterator = query.getIterator())
    {
      return iterator.hasNext() ? iterator.next() : null;
    }
  }

  @Test
  public void testRawUploadStartsLidarProcessing() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      // Generating a GSM without a COPC reads the COPC of an existing
      // product. There is none, so the task completes without running
      // Silvimetric.
      LidarProcessConfiguration configuration = new LidarProcessConfiguration();
      configuration.setProductName("lidar_test");
      configuration.setGenerateGSM(true);

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), true, configuration);

        assertUploadComplete(pair.getFirst());
        verify(odmService, never()).taskNew(any(), Mockito.anyBoolean(), any(), any(), any());

        LidarProcessingTask task = getLidarTask(event.getUploadId());

        try
        {
          Assert.assertNotNull(task);
          Assert.assertEquals(collection.getOid(), task.getComponent());
          Assert.assertEquals(ODMStatus.COMPLETED.getLabel(), task.getStatus());
          Assert.assertEquals("No point cloud files to be processed.", task.getMessage());
        }
        finally
        {
          if (task != null)
          {
            LidarProcessingTask.get(task.getOid()).delete();
          }
        }
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testRawUploadWithoutLidarProcessDoesNothing() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      LidarProcessConfiguration configuration = new LidarProcessConfiguration();
      configuration.setProductName("lidar_test");

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), true, configuration);

        assertUploadComplete(pair.getFirst());
        Assert.assertNull(getLidarTask(event.getUploadId()));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /*
   * COG handling of ortho and DEM uploads
   */

  private ApplicationFileResource copyOrthoTif(String name) throws Exception
  {
    File copy = new File(temp.getRoot(), name);

    Files.copy(new File(this.getClass().getResource("/" + ORTHO_TIF).toURI()).toPath(), copy.toPath());

    return new FileResource(copy);
  }

  @Test
  public void testValidCogIsRenamed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(true).when(factory).isValidCog(any());

      // No processing flags, so only the upload is tested
      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, getResource(ORTHO_TIF), true, new ODMProcessConfiguration("test"));

        // A COG is uploaded with the .cog.tif extension
        verify(remoteFileService).uploadFile(any(File.class), endsWith("ortho/odm_orthophoto_test.cog.tif"), any());
        verify(remoteFileService, never()).uploadFile(any(File.class), endsWith("ortho/" + ORTHO_TIF), any());

        assertUploadComplete(pair.getFirst());
        Assert.assertTrue(getActions(pair.getFirst(), TaskActionType.ERROR).isEmpty());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testValidCogWithCogExtensionIsNotRenamed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(true).when(factory).isValidCog(any());

      ApplicationFileResource cog = copyOrthoTif("already.cog.tif");

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, cog, true, new ODMProcessConfiguration("test"));

        verify(remoteFileService).uploadFile(eq(cog.getUnderlyingFile()), endsWith("ortho/already.cog.tif"), any());

        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testInvalidCogIsRenamedToTif() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(false).when(factory).isValidCog(any());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.DEM, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.DEM, copyOrthoTif("fake.cog.tif"), true, new ODMProcessConfiguration("test"));

        // A file claiming to be a COG which isn't one is uploaded as a plain
        // tif, with an error action telling the user
        verify(remoteFileService).uploadFile(any(File.class), endsWith("dem/fake.tif"), any());
        verify(remoteFileService, never()).uploadFile(any(File.class), endsWith("dem/fake.cog.tif"), any());

        List<String> errors = getActions(pair.getFirst(), TaskActionType.ERROR);

        Assert.assertTrue(errors.toString(), errors.contains("Uploaded file ends with cog extension, but did not pass cog validation."));

        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testNonTifIsNotValidated() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, getResource("sample.pdf"), true, new ODMProcessConfiguration("test"));

        verify(factory, never()).isValidCog(any());
        assertUploadComplete(pair.getFirst());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testUnprocessedUploadIsNotValidated() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, getResource(ORTHO_TIF), false, new ODMProcessConfiguration("test"));

        verify(factory, never()).isValidCog(any());

        // Nor is it processed
        Assert.assertNull(OrthoProcessingTask.getByUploadId(pair.getSecond().getUploadId()));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testCopyFailureFailsUpload() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(false).when(factory).isValidCog(any());

      // Copying the file to rename it fails, because it doesn't exist
      FileResource missing = new FileResource(new File(temp.getRoot(), "missing.cog.tif"));

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, true);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, missing, true, new ODMProcessConfiguration("test"));

        WorkflowTask task = WorkflowTask.get(pair.getFirst().getOid());

        Assert.assertEquals(WorkflowTaskStatus.ERROR.toString(), task.getStatus());
        Assert.assertTrue(getActions(task, TaskActionType.ERROR).stream().anyMatch(message -> message.startsWith("Error while uploading file")));

        // Nothing is uploaded or processed
        verify(remoteFileService, never()).uploadFile(any(), any(), any());
        Assert.assertNull(OrthoProcessingTask.getByUploadId(pair.getSecond().getUploadId()));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /*
   * Products
   */

  @Test
  public void testArtifactUploadReplacesExistingArtifacts() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Product product = getProduct();

      List<String> before = getDocumentNames(product);

      Assert.assertTrue(before.contains("test.cog.tif"));
      Assert.assertTrue(before.contains("test.png"));

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setProductName(product.getProductName());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, getResource(ORTHO_TIF), false, configuration);

        // The old ortho artifacts are deleted from the product and from S3
        List<String> after = getDocumentNames(getProduct());

        Assert.assertFalse(after.contains("test.cog.tif"));
        Assert.assertFalse(after.contains("test.png"));
        Assert.assertTrue(collection.getDocuments().stream().anyMatch(doc -> doc.getName().equals(ORTHO_TIF)));

        verify(remoteFileService).deleteObjects(endsWith("ortho/test.cog.tif"), eq(AppProperties.getBucketName()));
        verify(remoteFileService).deleteObjects(endsWith("ortho/test.png"), eq(AppProperties.getBucketName()));

        // Artifacts in other folders are kept
        Assert.assertTrue(collection.getDocuments().stream().anyMatch(doc -> doc.getName().equals("test.jpg")));

        Assert.assertEquals(product.getOid(), WorkflowTask.get(pair.getFirst().getOid()).getProductId());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testArtifactUploadCreatesProduct() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setProductName("new_product");

      Assert.assertNull(Product.find(collection, "new_product"));

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.DEM + "/dsm", false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.DEM + "/dsm", getResource(ORTHO_TIF), false, configuration);

        Product product = Product.find(collection, "new_product");

        Assert.assertNotNull(product);
        Assert.assertEquals(product.getOid(), WorkflowTask.get(pair.getFirst().getOid()).getProductId());

        // dem/dsm is uploaded to the dem folder
        verify(remoteFileService).uploadFile(any(File.class), endsWith("dem/" + ORTHO_TIF), any());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testRawUploadHasNoProduct() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      int products = collection.getProducts().size();

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), false, new ODMProcessConfiguration("test"));

        // Runway stores an unset reference as an empty string
        Assert.assertTrue(StringUtils.isBlank(WorkflowTask.get(pair.getFirst().getOid()).getProductId()));
        Assert.assertEquals(products, collection.getProducts().size());

        // Raw files are never removed by an upload
        Assert.assertTrue(collection.getDocuments().stream().anyMatch(doc -> doc.getName().equals("test.jpg")));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testVideoUploadIsNotProcessed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      File video = new File(this.getClass().getResource("/raw/SampleVideo_1280x720_5mb.mp4").toURI());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.VIDEO, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.VIDEO, new FileResource(video), true, new ODMProcessConfiguration("test"));

        assertUploadComplete(pair.getFirst());
        verify(remoteFileService).uploadFile(any(File.class), endsWith("video/SampleVideo_1280x720_5mb.mp4"), any());

        // Runway stores an unset reference as an empty string
        Assert.assertTrue(StringUtils.isBlank(WorkflowTask.get(pair.getFirst().getOid()).getProductId()));
        Assert.assertNull(OrthoProcessingTask.getByUploadId(event.getUploadId()));
        Assert.assertNull(ODMProcessingTask.getByUploadId(event.getUploadId()));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /*
   * Artifact processing
   */

  @Test
  public void testArtifactProcessingFailureFailsProcessingTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(false).when(factory).isValidCog(any());
      doThrow(new RuntimeException("GDAL is broken")).when(factory).cogTif(anyString(), any(), any(), any());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.ORTHO, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.ORTHO, getResource(ORTHO_TIF), true, new ODMProcessConfiguration("test"));

        // The upload itself succeeded
        assertUploadComplete(pair.getFirst());

        OrthoProcessingTask task = OrthoProcessingTask.getByUploadId(event.getUploadId());

        Assert.assertNotNull(task);
        Assert.assertEquals(ODMStatus.FAILED.getLabel(), task.getStatus());
        Assert.assertTrue(task.getMessage(), task.getMessage().startsWith("An error was encountered while processing the imagery."));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testArtifactProcessingTaskCopiesUploadTask() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setProductName(Area51DataSet.PRODUCT.getProductName());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.DEM + "/dtm", false);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.DEM + "/dtm", getResource(ORTHO_TIF), true, configuration);

        OrthoProcessingTask task = OrthoProcessingTask.getByUploadId(event.getUploadId());

        Assert.assertNotNull(task);
        Assert.assertEquals(collection.getOid(), task.getComponent());
        Assert.assertEquals(ImageryComponent.DEM + "/dtm", task.getUploadTarget());
        Assert.assertEquals(Area51DataSet.PRODUCT.getProductName(), task.getProductName());
        Assert.assertEquals(Area51DataSet.USER_ADMIN.getServerObject().getOid(), task.getGeoprismUserOid());
        Assert.assertFalse(task.getProcessDem());
        Assert.assertFalse(task.getProcessOrtho());
        Assert.assertFalse(task.getProcessPtcloud());
        Assert.assertEquals(ODMStatus.COMPLETED.getLabel(), task.getStatus());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /*
   * Missing upload messages
   */

  private MissingUploadMessage createMissingUploadMessage()
  {
    MissingUploadMessage message = new MissingUploadMessage();
    message.setComponent(collection.getOid());
    message.setGeoprismUser(Area51DataSet.USER_ADMIN.getServerObject());
    message.apply();

    return message;
  }

  private long countMissingUploadMessages()
  {
    MissingUploadMessageQuery query = new MissingUploadMessageQuery(new QueryFactory());
    query.WHERE(query.getComponent().EQ(collection.getOid()));

    return query.getCount();
  }

  @Test
  public void testUploadRemovesMissingUploadMessage() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      createMissingUploadMessage();

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, false);

      try
      {
        pair.getSecond().handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), false, new ODMProcessConfiguration("test"));

        Assert.assertEquals(0, countMissingUploadMessages());
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  @Test
  public void testFailedUploadKeepsMissingUploadMessage() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      MissingUploadMessage message = createMissingUploadMessage();

      doThrow(new RuntimeException("S3 is unavailable")).when(remoteFileService).uploadFile(any(), anyString(), any());

      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, true);

      try
      {
        CollectionUploadEvent event = pair.getSecond();

        event.handleUploadFinish(pair.getFirst(), ImageryComponent.RAW, getRawArchive(), true, new ODMProcessConfiguration("test"));

        // No file was uploaded, so the message stays and ODM isn't started
        Assert.assertEquals(1, countMissingUploadMessages());
        Assert.assertFalse(getActions(pair.getFirst(), TaskActionType.ERROR).isEmpty());
        verify(odmService, never()).taskNew(any(), Mockito.anyBoolean(), any(), any(), any());
      }
      finally
      {
        MissingUploadMessage.get(message.getOid()).delete();

        pair.getSecond().delete();
      }
    });
  }

  /*
   * Static methods
   */

  @Test
  @Request
  public void testIsMultispectral()
  {
    Assert.assertFalse(CollectionUploadEvent.isMultispectral(collection));
    Assert.assertFalse(CollectionUploadEvent.isMultispectral(Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject()));
  }

  @Test
  public void testGetByUploadId() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Pair<WorkflowTask, CollectionUploadEvent> pair = this.createEvent(ImageryComponent.RAW, false);

      try
      {
        Assert.assertEquals(pair.getSecond().getOid(), CollectionUploadEvent.getByUploadId(pair.getSecond().getUploadId()).getOid());
        Assert.assertNull(CollectionUploadEvent.getByUploadId(UUID.randomUUID().toString()));
      }
      finally
      {
        pair.getSecond().delete();
      }
    });
  }

  /*
   * Helpers
   */

  private ArchiveFileResource getRawArchive() throws Exception
  {
    File file = FileTestUtils.createZip(this.getClass().getResource("/raw").toURI());

    return new ArchiveFileResource(new FileResource(file));
  }

  private ApplicationFileResource getResource(String name) throws Exception
  {
    return new FileResource(new File(this.getClass().getResource("/" + name).toURI()));
  }

  private static Product getProduct()
  {
    return Product.find(Area51DataSet.COLLECTION_FISHBED.getServerObject(), Area51DataSet.PRODUCT.getProductName());
  }

  private static List<String> getDocumentNames(Product product)
  {
    return product.getDocuments().stream().map(DocumentIF::getName).collect(Collectors.toList());
  }

  private static List<String> getActions(WorkflowTask task, TaskActionType type)
  {
    return WorkflowTask.get(task.getOid()).getActions().stream() //
        .filter(action -> type.getType().equals(action.getActionType())) //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }

  private static void assertUploadComplete(WorkflowTask task)
  {
    WorkflowTask reloaded = WorkflowTask.get(task.getOid());

    Assert.assertEquals(WorkflowTaskStatus.COMPLETE.toString(), reloaded.getStatus());
    Assert.assertEquals("The upload successfully completed.  All files except those mentioned were archived.", reloaded.getMessage());
  }

  private Pair<WorkflowTask, CollectionUploadEvent> createEvent(String uploadTarget, boolean createProduct)
  {
    GeoprismUser user = GeoprismUser.getByUsername(Area51DataSet.ADMIN_USER_NAME);

    String uploadId = UUID.randomUUID().toString();

    WorkflowTask task = (WorkflowTask) collection.createWorkflowTask(uploadId, uploadTarget);
    task.setGeoprismUser(user);
    task.setProcessDem(createProduct);
    task.setProcessOrtho(createProduct);
    task.setProcessPtcloud(createProduct);
    task.setStatus(WorkflowTaskStatus.PROCESSING.toString());
    task.setMessage("100% complete");
    task.apply();

    CollectionUploadEvent event = new CollectionUploadEvent();
    event.setGeoprismUser(user);
    event.setUploadId(uploadId);
    event.setComponent(collection.getOid());
    event.apply();

    return new Pair<WorkflowTask, CollectionUploadEvent>(task, event);
  }

}
