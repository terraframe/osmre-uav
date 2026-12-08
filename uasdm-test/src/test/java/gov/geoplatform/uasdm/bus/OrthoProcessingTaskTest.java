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
package gov.geoplatform.uasdm.bus;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.FileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Document;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.mock.MockIndex;
import gov.geoplatform.uasdm.mock.MockIndex.IndexActionType;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.processing.ArtifactProcessorFactory;
import gov.geoplatform.uasdm.processing.CogTifProcessor;
import gov.geoplatform.uasdm.processing.ODMZipPostProcessor;
import gov.geoplatform.uasdm.processing.Processor;
import gov.geoplatform.uasdm.processing.S3FileUpload;
import gov.geoplatform.uasdm.service.business.IndexService;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;

/**
 * Tests which processors {@link OrthoProcessingTask} runs for each kind of
 * upload. The processors run GDAL, so the {@link ArtifactProcessorFactory} is
 * stubbed to return mocks, recorded by method and S3 path. The end-to-end
 * processing with GDAL is covered by CollectionUploadEventTest.
 */
public class OrthoProcessingTaskTest extends Area51DataTest
{
  private static final String              ORTHO_TIF      = "odm_orthophoto_test.tif";

  private static final String              DSM_HILLSHADE  = ODMZipPostProcessor.DEM_GDAL + "/dsm" + CogTifProcessor.COG_EXTENSION;

  private static final String              DTM_HILLSHADE  = ODMZipPostProcessor.DEM_GDAL + "/dtm" + CogTifProcessor.COG_EXTENSION;

  @Autowired
  private ArtifactProcessorFactory         factory;

  @Autowired
  private IndexService                     index;

  private Collection                       collection;

  /**
   * Processors the factory created, keyed by "method:s3Path"
   */
  private final Map<String, Processor>     processors     = new LinkedHashMap<>();

  private final List<OrthoProcessingTask>  tasks          = new ArrayList<>();

  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    // doReturn and doAnswer, because when(...) would call the real method of
    // the factory. Spring removes these stubs after each test.
    doReturn(false).when(factory).isGeoreferencedArchive(any());
    doReturn(false).when(factory).isValidCog(any());
    doReturn(true).when(factory).isPotreeEnabled();

    doAnswer(recordProcessor()).when(factory).georeferenceArchive(anyString(), any(), any(), any());
    doAnswer(recordProcessor()).when(factory).cogTif(anyString(), any(), any(), any());
    doAnswer(recordProcessor()).when(factory).png(anyString(), any(), any(), any());
    doAnswer(recordProcessor()).when(factory).hillshade(anyString(), any(), any(), any());
    doAnswer(recordProcessor()).when(factory).potreeConverter(anyString(), any(), any(), any());

    ( (MockIndex) index ).reset();
  }

  @After
  @Request
  public void tearDown()
  {
    for (OrthoProcessingTask task : tasks)
    {
      OrthoProcessingTask.get(task.getOid()).delete();
    }

    testData.tearDownInstanceData();
  }

  /**
   * Returns a mock of the factory method's return type, recorded under the
   * method's name and the S3 path it was given.
   */
  private Answer<Processor> recordProcessor()
  {
    return invocation -> {
      Processor processor = (Processor) Mockito.mock(invocation.getMethod().getReturnType());

      this.processors.put(invocation.getMethod().getName() + ":" + invocation.getArgument(0), processor);

      return processor;
    };
  }

  private Processor processor(String method, String s3Path)
  {
    Processor processor = this.processors.get(method + ":" + s3Path);

    Assert.assertNotNull("Expected " + method + " for [" + s3Path + "], created: " + this.processors.keySet(), processor);

    return processor;
  }

  private void assertCreated(String... keys)
  {
    Assert.assertEquals(new LinkedHashSet<>(Arrays.asList(keys)), this.processors.keySet());
  }

  private OrthoProcessingTask createTask(String uploadTarget, boolean processOrtho, boolean processDem, boolean processPtcloud)
  {
    OrthoProcessingTask task = new OrthoProcessingTask();
    task.setUploadId(UUID.randomUUID().toString());
    task.setComponent(collection.getOid());
    task.setGeoprismUser(Area51DataSet.USER_ADMIN.getServerObject());
    task.setStatus(ODMStatus.RUNNING.getLabel());
    task.setProcessOrtho(processOrtho);
    task.setProcessDem(processDem);
    task.setProcessPtcloud(processPtcloud);
    task.setUploadTarget(uploadTarget);
    task.setTaskLabel("Ortho processing test");
    task.setProductName(Area51DataSet.PRODUCT.getProductName());
    task.apply();

    this.tasks.add(task);

    return task;
  }

  private static ApplicationFileResource getResource(String name) throws Exception
  {
    return new FileResource(new File(OrthoProcessingTaskTest.class.getResource("/" + name).toURI()));
  }

  private static Product getProduct()
  {
    return Product.find(Area51DataSet.COLLECTION_FISHBED.getServerObject(), Area51DataSet.PRODUCT.getProductName());
  }

  private static void assertCompleted(OrthoProcessingTask task)
  {
    OrthoProcessingTask reloaded = OrthoProcessingTask.get(task.getOid());

    Assert.assertEquals(ODMStatus.COMPLETED.getLabel(), reloaded.getStatus());
    Assert.assertEquals("Artifact has been processed", reloaded.getMessage());
  }

  /*
   * Orthophotos
   */

  @Test
  public void testOrthoTif() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.ORTHO, true, false, false);
      task.initiate(infile);

      // A tif which is not a COG is converted, then a PNG preview is made
      assertCreated("cogTif:ortho/odm_orthophoto_test.cog.tif", "png:ortho/odm_orthophoto_test.png");

      verify(processor("cogTif", "ortho/odm_orthophoto_test.cog.tif")).process(infile);
      verify(processor("png", "ortho/odm_orthophoto_test.png")).process(infile);

      assertCompleted(task);
    });
  }

  @Test
  public void testOrthoCog() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(true).when(factory).isValidCog(any());

      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.ORTHO, true, false, false);
      task.initiate(infile);

      // A COG needs no conversion, only the PNG preview
      assertCreated("png:ortho/odm_orthophoto_test.png");

      verify(processor("png", "ortho/odm_orthophoto_test.png")).process(infile);

      assertCompleted(task);
    });
  }

  @Test
  public void testOrthoGeoreferencedArchive() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(true).when(factory).isGeoreferencedArchive(any());

      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.ORTHO, true, false, false);
      task.initiate(infile);

      assertCreated("georeferenceArchive:ortho/gdal_orthophoto.tif", "cogTif:ortho/gdal_orthophoto.cog.tif", "png:ortho/gdal_orthophoto.png");

      S3FileUpload georeference = (S3FileUpload) processor("georeferenceArchive", "ortho/gdal_orthophoto.tif");
      Processor cog = processor("cogTif", "ortho/gdal_orthophoto.cog.tif");
      Processor png = processor("png", "ortho/gdal_orthophoto.png");

      // The COG and PNG are made from the georeferenced tif, so they run
      // downstream of the georeference processor rather than on the upload
      verify(georeference).addDownstream(cog);
      verify(georeference).addDownstream(png);
      verify(georeference).process(infile);
      verify(cog, never()).process(any());
      verify(png, never()).process(any());

      assertCompleted(task);
    });
  }

  @Test
  public void testOrthoNotProcessed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      OrthoProcessingTask task = createTask(ImageryComponent.ORTHO, false, true, true);
      task.initiate(getResource(ORTHO_TIF));

      // Only the flag for the upload target matters
      assertCreated();
      assertCompleted(task);
    });
  }

  /*
   * DEMs
   */

  @Test
  public void testDem() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.DEM, false, true, false);
      task.initiate(infile);

      // Without dsm or dtm in the target, the DEM is treated as a DSM
      assertCreated("cogTif:dem/dsm.cog.tif", "hillshade:" + DSM_HILLSHADE);

      S3FileUpload cog = (S3FileUpload) processor("cogTif", "dem/dsm.cog.tif");
      Processor hillshade = processor("hillshade", DSM_HILLSHADE);

      verify(cog).addDownstream(hillshade);
      verify(cog).process(infile);
      verify(hillshade, never()).process(any());

      assertCompleted(task);
    });
  }

  @Test
  public void testDemDsm() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.DEM + "/dsm", false, true, false);
      task.initiate(infile);

      assertCreated("cogTif:dem/dsm.cog.tif", "hillshade:" + DSM_HILLSHADE);

      verify(processor("cogTif", "dem/dsm.cog.tif")).process(infile);

      assertCompleted(task);
    });
  }

  @Test
  public void testDemDtm() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.DEM + "/dtm", false, true, false);
      task.initiate(infile);

      assertCreated("cogTif:dem/dtm.cog.tif", "hillshade:" + DTM_HILLSHADE);

      S3FileUpload cog = (S3FileUpload) processor("cogTif", "dem/dtm.cog.tif");

      verify(cog).addDownstream(processor("hillshade", DTM_HILLSHADE));
      verify(cog).process(infile);

      assertCompleted(task);
    });
  }

  @Test
  public void testDemCog() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(true).when(factory).isValidCog(any());

      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.DEM + "/dtm", false, true, false);
      task.initiate(infile);

      // A COG needs no conversion, only the hillshade
      assertCreated("hillshade:" + DTM_HILLSHADE);

      verify(processor("hillshade", DTM_HILLSHADE)).process(infile);

      assertCompleted(task);
    });
  }

  @Test
  public void testDemGeoreferencedArchive() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(true).when(factory).isGeoreferencedArchive(any());

      ApplicationFileResource infile = getResource(ORTHO_TIF);

      OrthoProcessingTask task = createTask(ImageryComponent.DEM + "/dtm", false, true, false);
      task.initiate(infile);

      assertCreated("cogTif:dem/gdal_dem.cog.tif", "hillshade:" + DTM_HILLSHADE, "georeferenceArchive:dem/gdal_dem.tif");

      S3FileUpload georeference = (S3FileUpload) processor("georeferenceArchive", "dem/gdal_dem.tif");
      S3FileUpload cog = (S3FileUpload) processor("cogTif", "dem/gdal_dem.cog.tif");
      Processor hillshade = processor("hillshade", DTM_HILLSHADE);

      // georeference -> COG -> hillshade
      verify(georeference).addDownstream(cog);
      verify(cog).addDownstream(hillshade);
      verify(georeference).process(infile);
      verify(cog, never()).process(any());
      verify(hillshade, never()).process(any());

      assertCompleted(task);
    });
  }

  @Test
  public void testDemNotProcessed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      OrthoProcessingTask task = createTask(ImageryComponent.DEM + "/dsm", true, false, true);
      task.initiate(getResource(ORTHO_TIF));

      assertCreated();
      assertCompleted(task);
    });
  }

  /*
   * Point clouds
   */

  @Test
  public void testPtcloud() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ApplicationFileResource infile = getResource("odm_georeferenced_model.laz");

      OrthoProcessingTask task = createTask(ImageryComponent.PTCLOUD, false, false, true);
      task.initiate(infile);

      assertCreated("potreeConverter:" + ODMZipPostProcessor.POTREE);

      verify(processor("potreeConverter", ODMZipPostProcessor.POTREE)).process(infile);

      assertCompleted(task);
    });
  }

  @Test
  public void testPtcloudWithoutPotree() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      doReturn(false).when(factory).isPotreeEnabled();

      OrthoProcessingTask task = createTask(ImageryComponent.PTCLOUD, false, false, true);
      task.initiate(getResource("odm_georeferenced_model.laz"));

      assertCreated();
      assertCompleted(task);
    });
  }

  @Test
  public void testPtcloudNotProcessed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      OrthoProcessingTask task = createTask(ImageryComponent.PTCLOUD, true, true, false);
      task.initiate(getResource("odm_georeferenced_model.laz"));

      assertCreated();
      assertCompleted(task);
    });
  }

  /*
   * Product handling
   */

  @Test
  public void testUploadedDocumentIsAddedToProduct() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Product product = getProduct();

      // The upload itself, as CollectionUploadEvent stores it before
      // processing
      String key = collection.getS3location(product, ImageryComponent.ORTHO + "/" + ORTHO_TIF);
      Document upload = Document.createIfNotExist(collection, key, ORTHO_TIF, DocumentIF.Metadata.build("", "", null, null, null, 0L));

      try
      {
        Assert.assertFalse(product.getDocuments().stream().anyMatch(doc -> doc.getOid().equals(upload.getOid())));

        createTask(ImageryComponent.ORTHO, true, false, false).initiate(getResource(ORTHO_TIF));

        Assert.assertTrue(getProduct().getDocuments().stream().anyMatch(doc -> doc.getOid().equals(upload.getOid())));
      }
      finally
      {
        Document.get(upload.getOid()).delete();
      }
    });
  }

  @Test
  public void testProductIsCreated() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      String productName = "ortho_processing_test";

      OrthoProcessingTask task = createTask(ImageryComponent.ORTHO, true, false, false);
      task.appLock();
      task.setProductName(productName);
      task.apply();

      Assert.assertNull(Product.find(collection, productName));

      task.initiate(getResource(ORTHO_TIF));

      Product product = Product.find(collection, productName);

      try
      {
        Assert.assertNotNull(product);
        assertCompleted(task);
      }
      finally
      {
        if (product != null)
        {
          product.delete();
        }
      }
    });
  }

  @Test
  public void testUnpublishedProductIsNotCopied() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Assert.assertFalse(getProduct().isPublished());

      createTask(ImageryComponent.ORTHO, true, false, false).initiate(getResource(ORTHO_TIF));

      verify(remoteFileService, never()).copyObject(anyString(), anyString(), anyString(), anyString());
    });
  }

  @Test
  public void testPublishedProductIsCopiedToPublicBucket() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Product product = getProduct();
      product.setPublished(true);
      product.apply();

      List<DocumentIF> mappable = product.getMappableDocuments();

      Assert.assertFalse(mappable.isEmpty());

      createTask(ImageryComponent.ORTHO, true, false, false).initiate(getResource(ORTHO_TIF));

      for (DocumentIF document : mappable)
      {
        verify(remoteFileService).copyObject(document.getS3location(), AppProperties.getBucketName(), document.getS3location(), AppProperties.getPublicBucketName());
      }
    });
  }

  /*
   * Indexing
   */

  private boolean isStacItemIndexed(Product product)
  {
    return ( (MockIndex) index ).getActions().stream().anyMatch(action -> action.getType().equals(IndexActionType.CREATE_STAC) && action.getObjects()[0].equals(product.getOid()));
  }

  @Test
  public void testPublicComponentIsIndexed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Assert.assertFalse(collection.isPrivate());

      createTask(ImageryComponent.ORTHO, true, false, false).initiate(getResource(ORTHO_TIF));

      Assert.assertTrue(isStacItemIndexed(getProduct()));
    });
  }

  @Test
  public void testPrivateComponentIsNotIndexed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Collection privateCollection = Collection.get(collection.getOid());
      privateCollection.setIsPrivate(true);
      privateCollection.apply();

      ( (MockIndex) index ).reset();

      createTask(ImageryComponent.ORTHO, true, false, false).initiate(getResource(ORTHO_TIF));

      Assert.assertFalse(isStacItemIndexed(getProduct()));
    });
  }

  /*
   * getByUploadId
   */

  @Test
  @Request
  public void testGetByUploadId()
  {
    OrthoProcessingTask task = createTask(ImageryComponent.ORTHO, true, false, false);

    Assert.assertEquals(task.getOid(), OrthoProcessingTask.getByUploadId(task.getUploadId()).getOid());
    Assert.assertNull(OrthoProcessingTask.getByUploadId(UUID.randomUUID().toString()));
  }
}
