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
package gov.geoplatform.uasdm.graph;

import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.runwaysdk.dataaccess.ProgrammingErrorException;
import com.runwaysdk.session.Request;
import com.runwaysdk.session.RequestType;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.CannotDeleteProcessingCollection;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask;
import gov.geoplatform.uasdm.bus.CollectionReport;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.model.CollectionIF;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.ProductIF;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.CollectionReportQueue;
import gov.geoplatform.uasdm.view.SiteObject;
import gov.geoplatform.uasdm.view.SiteObjectsResultSet;

/**
 * Tests the behaviour {@link Collection} adds to {@link UasComponent}. The
 * shared component behaviour, such as excludes and the missing metadata
 * messages, is tested in {@link UasComponentTest}.
 *
 * The download methods count downloads on the collection report through the
 * background report queue, so those tests drain the queue before checking the
 * count.
 */
public class CollectionTest extends Area51DataTest
{
  private Collection collection;

  @Override
  @Before
  @Request
  public void setUp()
  {
    // A locked product can not be deleted, so unlock it before the test data
    // is torn down and created again
    unlockProduct();

    super.setUp();

    // Saving the test data queues report updates, wait for them so they do not
    // change the report while a test checks it
    CollectionReportQueue.drain();

    this.collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    unlockProduct();

    super.tearDown();
  }

  /**
   * {@link #testApplyPIIConcern()} locks the test product
   */
  private static void unlockProduct()
  {
    Product product = Area51DataSet.PRODUCT.getServerObject();

    if (product != null && product.isLocked())
    {
      product.setLocked(false);
      product.apply();
    }
  }

  @Test
  @Request
  public void testGetMetadata()
  {
    Optional<CollectionMetadata> metadata = this.collection.getMetadata();

    Assert.assertTrue(metadata.isPresent());
    Assert.assertEquals(Area51DataSet.UAV.getServerObject().getOid(), metadata.get().getUav().getOid());
    Assert.assertEquals(Area51DataSet.SENSOR.getServerObject().getOid(), metadata.get().getSensor().getOid());
  }

  @Test
  @Request
  public void testGetUavAndSensor()
  {
    Assert.assertEquals(Area51DataSet.UAV.getServerObject().getOid(), this.collection.getUav().getOid());
    Assert.assertEquals(Area51DataSet.SENSOR.getServerObject().getOid(), this.collection.getSensor().getOid());
  }

  @Test
  @Request
  public void testGetUavAndSensorWhenNotSet()
  {
    Collection collection = new Collection();

    Assert.assertNull(collection.getUav());
    Assert.assertNull(collection.getSensor());
  }

  @Test
  @Request
  public void testGetFormatFromMetadata()
  {
    CollectionMetadata metadata = this.collection.getMetadata().get();
    metadata.setFormat(CollectionFormat.STILL_MULTISPECTRAL);
    metadata.apply();

    // The metadata format wins over the legacy collection attribute
    this.collection.setSCollectionFormat(CollectionFormat.LIDAR.name());

    Assert.assertEquals(CollectionFormat.STILL_MULTISPECTRAL, this.collection.getFormat());
  }

  @Test
  @Request
  public void testGetFormatFromLegacyAttribute()
  {
    this.collection.setSCollectionFormat(CollectionFormat.LIDAR.name());

    Assert.assertEquals(CollectionFormat.LIDAR, this.collection.getFormat());
  }

  @Test
  @Request
  public void testGetFormatWhenNotSet()
  {
    this.collection.setSCollectionFormat(null);

    Assert.assertNull(this.collection.getFormat());
  }

  @Test
  @Request
  public void testSensorTypeFlags()
  {
    // The RGB sensor has no multispectral, radiometric or lidar formats
    Assert.assertFalse(this.collection.isMultiSpectral());
    Assert.assertFalse(this.collection.isRadiometric());
    Assert.assertFalse(this.collection.isLidar());
  }

  @Test
  @Request
  public void testIsMultiSpectralFromSensor()
  {
    CollectionMetadata metadata = this.collection.getMetadata().get();
    metadata.setSensor(Area51DataSet.SENSOR_MULTISPECTRAL.getServerObject());
    metadata.apply();

    Assert.assertTrue(this.collection.isMultiSpectral());
    Assert.assertFalse(this.collection.isRadiometric());
    Assert.assertFalse(this.collection.isLidar());
  }

  @Test
  @Request
  public void testSensorTypeFlagsFromFormat()
  {
    CollectionMetadata metadata = this.collection.getMetadata().get();
    metadata.setFormat(CollectionFormat.LIDAR);
    metadata.apply();

    Assert.assertTrue(this.collection.isLidar());
    Assert.assertFalse(this.collection.isMultiSpectral());
    Assert.assertFalse(this.collection.isRadiometric());

    metadata.setFormat(CollectionFormat.STILL_RADIOMETRIC);
    metadata.apply();

    Assert.assertTrue(this.collection.isRadiometric());
    Assert.assertFalse(this.collection.isLidar());
  }

  @Test
  @Request
  public void testGetRaw()
  {
    List<DocumentIF> raw = this.collection.getRaw();

    Assert.assertEquals(1, raw.size());
    Assert.assertEquals(Area51DataSet.RAW_DOCUMENT.getServerObject().getOid(), raw.get(0).getOid());
    Assert.assertEquals(Long.valueOf(1L), this.collection.getRawCount());
  }

  @Test
  @Request
  public void testGetNumberOfChildren()
  {
    Assert.assertEquals(Long.valueOf(this.collection.getDocuments().size()), this.collection.getNumberOfChildren());
  }

  @Test
  @Request
  public void testHasNoChildren()
  {
    Assert.assertEquals(0, this.collection.getChildren().size());
    Assert.assertEquals(0, this.collection.getDerivedImageSets(null, null).size());
  }

  @Test(expected = UnsupportedOperationException.class)
  @Request
  public void testCreateDefaultChild()
  {
    this.collection.createDefaultChild();
  }

  @Test
  @Request
  public void testGetDerivedCollections()
  {
    List<CollectionIF> collections = this.collection.getDerivedCollections();

    Assert.assertEquals(1, collections.size());
    Assert.assertSame(this.collection, collections.get(0));
  }

  @Test
  @Request
  public void testSolrFields()
  {
    Assert.assertEquals("collectionId", this.collection.getSolrIdField());
    Assert.assertEquals("collectionName", this.collection.getSolrNameField());
  }

  @Test
  @Request
  public void testExpandClause()
  {
    List<String> clause = Collection.expandClause();

    Assert.assertEquals(1, clause.size());
    Assert.assertTrue(clause.get(0).startsWith("OUT('"));
  }

  @Test
  @Request
  public void testGetCompositeAttributes()
  {
    boolean hasMetadata = this.collection.getCompositeAttributes().stream().anyMatch(pair -> pair.getFirst() instanceof CollectionMetadata && pair.getSecond().size() == 13);

    Assert.assertTrue(hasMetadata);
  }

  @Test
  @Request
  public void testToMetadataMessage()
  {
    JSONObject message = this.collection.toMetadataMessage();

    Assert.assertEquals(this.collection.getName(), message.getString("collectionName"));
    Assert.assertEquals(this.collection.getOid(), message.getString("collectionId"));
    Assert.assertEquals("Metadata missing for collection [" + this.collection.getName() + "]", message.getString("message"));
    Assert.assertFalse(message.has("imageHeight"));
    Assert.assertFalse(message.has("imageWidth"));

    // The ancestors are listed from the site down
    JSONArray ancestors = message.getJSONArray("ancestors");

    Assert.assertEquals(3, ancestors.length());
    Assert.assertEquals(Area51DataSet.SITE_AREA_51.getName(), ancestors.getString(0));
    Assert.assertEquals(Area51DataSet.PROJECT_DREAMLAND.getName(), ancestors.getString(1));
    Assert.assertEquals(Area51DataSet.MISSION_HAVE_DOUGHNUT.getName(), ancestors.getString(2));
  }

  @Test
  @Request
  public void testToMetadataMessageWithImageSize()
  {
    this.collection.setImageHeight(100);
    this.collection.setImageWidth(200);

    JSONObject message = this.collection.toMetadataMessage();

    Assert.assertEquals(100, message.getInt("imageHeight"));
    Assert.assertEquals(200, message.getInt("imageWidth"));
  }

  @Test
  @Request
  public void testGetSiteObjectsRoot()
  {
    SiteObjectsResultSet result = this.collection.getSiteObjects(null, null, null);

    Assert.assertEquals(Long.valueOf(5L), result.getTotalObjects());

    List<SiteObject> objects = result.getObjects();

    String[] folders = new String[] { ImageryComponent.RAW, ImageryComponent.PTCLOUD, ImageryComponent.DEM, ImageryComponent.ORTHO, ImageryComponent.VIDEO };

    Assert.assertEquals(folders.length, objects.size());

    for (int i = 0; i < folders.length; i++)
    {
      SiteObject object = objects.get(i);

      Assert.assertEquals(folders[i], object.getName());
      Assert.assertEquals(this.collection.getOid() + "-" + folders[i], object.getId());
      Assert.assertEquals(this.collection.getOid(), object.getComponentId());
      Assert.assertEquals(SiteObject.FOLDER, object.getType());
    }
  }

  @Test(expected = ProgrammingErrorException.class)
  @Request
  public void testGetSiteObjectsPaginationOnlyForRaw()
  {
    this.collection.getSiteObjects(ImageryComponent.DEM, 1L, 10L);
  }

  @Test
  @Request
  public void testApplyDefaultsCollectionEndDate()
  {
    Calendar calendar = Calendar.getInstance();
    calendar.clear();
    calendar.set(2020, Calendar.JUNE, 15);

    Date date = calendar.getTime();

    this.collection.setCollectionDate(date);
    this.collection.setCollectionEndDate(null);
    this.collection.apply();

    Assert.assertEquals(date, Area51DataSet.COLLECTION_FISHBED.getServerObject().getCollectionEndDate());
  }

  @Test
  @Request
  public void testApplyPrivateWithUnpublishedProducts()
  {
    this.collection.setIsPrivate(true);
    this.collection.apply();

    Assert.assertTrue(Area51DataSet.COLLECTION_FISHBED.getServerObject().isPrivate());
  }

  @Test
  @Request
  public void testApplyPrivateWithPublishedProduct()
  {
    Product product = Area51DataSet.PRODUCT.getServerObject();
    product.setPublished(true);
    product.apply();

    this.collection.setIsPrivate(true);

    try
    {
      this.collection.apply();

      Assert.fail("A collection with a published product was made private");
    }
    catch (GenericException e)
    {
      // Expected
    }

    Assert.assertFalse(Area51DataSet.COLLECTION_FISHBED.getServerObject().isPrivate());
  }

  @Test
  public void testApplyPIIConcern()
  {
    // Locking the products needs a user session
    applyPIIConcern(testData.clientRequest.getSessionId());
  }

  @Request(RequestType.SESSION)
  public void applyPIIConcern(String sessionId)
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setHasPIIConcern(true);
    collection.apply();

    Collection updated = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    Assert.assertTrue(updated.hasPIIConcern());
    Assert.assertTrue(updated.isPrivate());
    Assert.assertTrue(Area51DataSet.PRODUCT.getServerObject().isLocked());
  }

  @Test
  @Request
  public void testApplyWithParent()
  {
    Calendar calendar = Calendar.getInstance();
    calendar.clear();
    calendar.set(2020, Calendar.JUNE, 15);

    Date date = calendar.getTime();

    String name = "Collection_Test_" + UUID.randomUUID().toString().substring(0, 8);

    UasComponentIF mission = Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();

    Collection collection = new Collection();
    collection.setName(name);
    collection.setFolderName(name);
    collection.setS3location(Area51DataSet.MISSION_HAVE_DOUGHNUT.getS3location() + name);
    collection.setCollectionDate(date);
    collection.setMetadataUploaded(true);

    try
    {
      collection.applyWithParent(mission);

      Collection applied = Collection.get(collection.getOid());

      // A new collection never starts with its metadata uploaded
      Assert.assertFalse(applied.getMetadataUploaded());
      Assert.assertEquals(date, applied.getCollectionEndDate());

      // Creates the folders and the report
      Mockito.verify(this.remoteFileService).createFolder(collection.buildRawKey());
      Mockito.verify(this.remoteFileService).createFolder(collection.buildPointCloudKey());
      Mockito.verify(this.remoteFileService).createFolder(collection.buildDemKey());
      Mockito.verify(this.remoteFileService).createFolder(collection.buildOrthoKey());

      List<CollectionReport> reports = applied.getReports();

      Assert.assertEquals(1, reports.size());
      Assert.assertEquals(name, reports.get(0).getCollectionName());
    }
    finally
    {
      if (!collection.isNew())
      {
        Collection.get(collection.getOid()).delete();
      }
    }
  }

  @Test
  @Request
  public void testGetReports()
  {
    List<CollectionReport> reports = this.collection.getReports();

    Assert.assertEquals(1, reports.size());
    Assert.assertEquals(this.collection.getOid(), reports.get(0).getCollection().getOid());
  }

  @Test
  @Request
  public void testGetTasks()
  {
    Assert.assertEquals(0, this.collection.getTasks().size());

    WorkflowTask task = this.createTask("Complete");

    List<AbstractWorkflowTask> tasks = this.collection.getTasks();

    Assert.assertEquals(1, tasks.size());
    Assert.assertEquals(task.getOid(), tasks.get(0).getOid());
  }

  @Test
  @Request
  public void testGetEvents()
  {
    Assert.assertEquals(0, this.collection.getEvents().size());
  }

  @Test
  @Request
  public void testGetStatus()
  {
    this.createTask("Processing");

    Assert.assertEquals("Processing", this.collection.getStatus());
  }

  @Test
  @Request
  public void testDeleteWhileProcessing()
  {
    this.createTask("Processing");

    try
    {
      this.collection.delete();

      Assert.fail("A collection which is processing was deleted");
    }
    catch (CannotDeleteProcessingCollection e)
    {
      Assert.assertEquals(this.collection.getName(), e.getCollectionName());
    }

    Assert.assertNotNull(Area51DataSet.COLLECTION_FISHBED.getServerObject());
  }

  @Test
  @Request
  public void testDelete()
  {
    CollectionReport report = this.collection.getReports().get(0);

    this.createTask("Complete");

    this.collection.delete();

    CollectionReportQueue.drain();

    Assert.assertNull(Area51DataSet.COLLECTION_FISHBED.getServerObject());

    // The tasks are deleted
    Assert.assertEquals(0, this.collection.getTasks().size());

    // The report is kept, but marked as deleted
    CollectionReport deleted = CollectionReport.get(report.getOid());

    Assert.assertFalse(deleted.getExists());
    Assert.assertNull(deleted.getCollection());

    // The folders are removed
    Mockito.verify(this.remoteFileService).deleteObjects(ArgumentMatchers.eq(this.collection.buildRawKey()), ArgumentMatchers.any());
  }

  @Test
  @Request
  public void testDownloadCountsDownload()
  {
    this.collection.download(this.collection.buildRawKey() + "test.jpg");

    Assert.assertEquals(Long.valueOf(1L), this.getDownloadCount());
  }

  @Test
  @Request
  public void testDownloadWithoutCount()
  {
    this.collection.download(this.collection.buildRawKey() + "test.jpg", false);

    Assert.assertEquals(Long.valueOf(0L), this.getDownloadCount());

    this.collection.download(this.collection.buildRawKey() + "test.jpg", true);

    Assert.assertEquals(Long.valueOf(1L), this.getDownloadCount());
  }

  @Test
  @Request
  public void testDownloadRangeCountsFromStart()
  {
    String key = this.collection.buildRawKey() + "test.jpg";

    // Only a range from the start of the file counts as a download
    this.collection.download(key, "bytes=100-200");

    Assert.assertEquals(Long.valueOf(0L), this.getDownloadCount());

    this.collection.download(key, "bytes=0-99");

    Assert.assertEquals(Long.valueOf(1L), this.getDownloadCount());
  }

  @Test
  @Request
  public void testGetHasAllZip()
  {
    Assert.assertNull(Area51DataSet.COLLECTION_FISHBED.getServerObject().getObjectValue(Collection.HASALLZIP));

    // The ODM run has no all zip output, so the value is calculated as false
    // and saved
    Assert.assertFalse(this.collection.getHasAllZip());
    Assert.assertEquals(Boolean.FALSE, Area51DataSet.COLLECTION_FISHBED.getServerObject().getObjectValue(Collection.HASALLZIP));
  }

  @Test
  @Request
  public void testGetAllZip()
  {
    // The mocked remote file service returns a single all zip in odm_all
    SiteObject allZip = this.collection.getAllZip();

    Assert.assertNotNull(allZip);
    Assert.assertTrue(allZip.getKey().endsWith("odm_all/all123.zip"));
  }

  @Test
  @Request
  public void testCreateDocumentIfNotExist()
  {
    String key = this.collection.buildRawKey() + "new.jpg";

    DocumentIF document = this.collection.createDocumentIfNotExist(key, "new.jpg", new DocumentIF.Metadata());

    Assert.assertNotNull(document.getOid());
    Assert.assertEquals(Long.valueOf(2L), this.collection.getRawCount());

    // Creating it again returns the same document
    Assert.assertEquals(document.getOid(), this.collection.createDocumentIfNotExist(key, "new.jpg", new DocumentIF.Metadata()).getOid());

    // The report counts the new raw image
    CollectionReportQueue.drain();

    Assert.assertEquals(Integer.valueOf(2), this.collection.getReports().get(0).getRawImagesCount());
  }

  @Test
  @Request
  public void testCreateProductIfNotExist()
  {
    ProductIF product = this.collection.createProductIfNotExist("collection_test_product");

    CollectionMetadata metadata = this.collection.getMetadata().get();

    // A new product is linked to the collection's metadata
    List<Product> products = metadata.getProducts();

    Assert.assertTrue(products.stream().anyMatch(p -> p.getOid().equals(product.getOid())));

    // Creating it again returns the same product
    Assert.assertEquals(product.getOid(), this.collection.createProductIfNotExist("collection_test_product").getOid());
  }

  @Test
  @Request
  public void testIsUAVReferenced()
  {
    Assert.assertTrue(Collection.isUAVReferenced(Area51DataSet.UAV.getServerObject()));
  }

  private WorkflowTask createTask(String status)
  {
    WorkflowTask task = new WorkflowTask();
    task.setGeoprismUser(Area51DataSet.USER_ADMIN.getServerObject());
    task.setComponent(this.collection.getOid());
    task.setUploadId("collection-test-" + UUID.randomUUID());
    task.setTaskLabel("Collection test");
    task.setStatus(status);
    task.apply();

    return task;
  }

  private Long getDownloadCount()
  {
    CollectionReportQueue.drain();

    return this.collection.getReports().get(0).getDownloadCounts();
  }
}
