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

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.locationtech.jts.geom.Envelope;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.runwaysdk.dataaccess.DuplicateDataException;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.InvalidUasComponentNameException;
import gov.geoplatform.uasdm.bus.UasComponentDeleteException;
import gov.geoplatform.uasdm.bus.CollectionReport;
import gov.geoplatform.uasdm.cog.TiTillerProxy.BBoxView;
import gov.geoplatform.uasdm.facade.RemoteFileFacade;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.model.StacItem;
import gov.geoplatform.uasdm.model.StacItem.Asset;
import gov.geoplatform.uasdm.model.StacItem.Properties;
import gov.geoplatform.uasdm.model.StacLink;
import gov.geoplatform.uasdm.remote.RemoteFileObject;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.test.TestUserInfo;
import gov.geoplatform.uasdm.view.SiteObject;

public class ProductTest extends Area51DataTest
{
  private Collection collection;

  private Product    product;

  private Document   target;

  private Document   source;

  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    product = collection.getProducts().get(0);
    target = Area51DataSet.ORTHO_DOCUMENT.getServerObject();
    source = Area51DataSet.RAW_DOCUMENT.getServerObject();
  }

  @After
  @Request
  public void tearDown()
  {
    if (product != null)
    {
      Product current = Product.get(product.getOid());

      if (current != null)
      {
        // A locked product can not be deleted
        if (current.isLocked())
        {
          current.setLocked(false);
          current.apply();
        }

        current.delete();
      }
    }

    testData.tearDownInstanceData();
  }

  @Test
  @Request
  public void testFind()
  {
    Product result = Product.find(collection, product.getProductName());

    Assert.assertNotNull(result);
    Assert.assertEquals(product.getOid(), result.getOid());
  }

  @Test
  @Request
  public void testGetCountGeneratedFromDocuments()
  {
    Assert.assertEquals(Integer.valueOf(1), product.getCountGeneratedFromDocuments());
  }

  @Test
  @Request
  public void testGetPageGeneratedFromDocuments()
  {
    Page<DocumentIF> page = product.getGeneratedFromDocuments(1, 10);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());

    List<DocumentIF> results = page.getResults();

    Assert.assertNotNull(results);
    Assert.assertEquals(1, results.size());
    Assert.assertEquals(source.getOid(), results.get(0).getOid());
  }

  @Test
  @Request
  public void testGetGeneratedFromDocuments()
  {
    List<DocumentIF> results = product.getGeneratedFromDocuments();

    Assert.assertNotNull(results);
    Assert.assertEquals(1, results.size());
    Assert.assertEquals(source.getOid(), results.get(0).getOid());
  }

  @Test
  @Request
  public void testGetDocuments()
  {
    List<DocumentIF> results = product.getDocuments();

    Assert.assertNotNull(results);
    Assert.assertEquals(2, results.size());
    Assert.assertEquals(target.getOid(), results.get(0).getOid());
  }

  @Test
  @Request
  public void testDelete() throws InterruptedException
  {
    product.delete();

    Assert.assertNull(Product.get(product.getOid()));
    Assert.assertNull(Document.get(target.getOid()));

    Thread.sleep(1000); // The QueuedCollectionReportProcessor should come along
                        // and clean this up for us.
    CollectionReport report = CollectionReport.getForCollection(collection).get(0);

    Assert.assertEquals(Integer.valueOf(0), report.getNumberOfProducts());

    // Assert.assertFalse(report.getProductsShared());
    // Assert.assertNull(report.getProduct());

    product = null;
  }

  @Test
  public void testDeleteWithoutOwner()
  {
    // The test collection has no owner, so only an admin may delete its
    // products
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Product product = Product.get(this.product.getOid());

      Assert.assertNull(product.getComponent().getOwnerOid());

      try
      {
        product.delete();

        Assert.fail("A user deleted a product of a component without an owner");
      }
      catch (UasComponentDeleteException e)
      {
        // Expected
      }
    });

    Assert.assertNotNull(getProduct(this.product.getOid()));
  }

  @Test
  public void testDeleteByOtherUser()
  {
    setCollectionOwner(Area51DataSet.USER_ADMIN);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      try
      {
        Product.get(this.product.getOid()).delete();

        Assert.fail("A user deleted a product of a component they do not own");
      }
      catch (UasComponentDeleteException e)
      {
        // Expected
      }
    });

    Assert.assertNotNull(getProduct(this.product.getOid()));
  }

  @Test
  public void testDeleteByOwner()
  {
    setCollectionOwner(Area51DataSet.USER_STANDARD);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Product.get(this.product.getOid()).delete();
    });

    Assert.assertNull(getProduct(this.product.getOid()));

    this.product = null;
  }

  /*
   * Creating products
   */

  @Test
  @Request
  public void testApplyInvalidProductName()
  {
    Product product = new Product();
    product.setName(collection.getName());
    product.setProductName("invalid name");

    try
    {
      product.apply(collection);

      Assert.fail("A product with an invalid name was created");
    }
    catch (InvalidUasComponentNameException e)
    {
      // Expected
    }

    Assert.assertNull(Product.find(collection, "invalid name"));
  }

  @Test
  @Request
  public void testApplyLocksProductOfPIICollection()
  {
    // Only set in memory: saving it would lock the existing products, which
    // needs a session
    collection.setHasPIIConcern(true);
    collection.setValue(Collection.OWNER, Area51DataSet.USER_ADMIN.getServerObject().getOid());

    Product created = Product.createIfNotExist(collection, "pii_product");

    try
    {
      // A new product of a collection with a PII concern is locked by its owner
      Assert.assertTrue(created.isLocked());
      Assert.assertEquals(collection.getOwnerOid(), created.getLockedByOid());
    }
    finally
    {
      unlockAndDelete(created);
    }
  }

  @Test
  @Request
  public void testCreateIfNotExist()
  {
    // An existing product is returned
    Assert.assertEquals(product.getOid(), Product.createIfNotExist(collection, product.getProductName()).getOid());

    Product created = Product.createIfNotExist(collection, "new_product");

    try
    {
      Assert.assertEquals(created.getOid(), Product.find(collection, "new_product").getOid());
      Assert.assertEquals(collection.getName(), created.getName());
      Assert.assertFalse(created.isPublished());
      Assert.assertNotNull(created.getLastUpdateDate());
      Assert.assertEquals(collection.getOid(), created.getComponent().getOid());
    }
    finally
    {
      created.delete();
    }
  }

  @Test
  @Request
  public void testCreateIfNotExistForMission()
  {
    Mission mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();

    Product created = Product.createIfNotExist(mission, "mission_product");

    try
    {
      // Only a collection's products may be primary
      Assert.assertEquals(Boolean.FALSE, created.getPrimary());
      Assert.assertEquals(mission.getOid(), created.getComponent().getOid());
    }
    finally
    {
      created.delete();
    }
  }

  @Test
  @Request
  public void testCreateIfNotExistOrThrow()
  {
    Product created = Product.createIfNotExistOrThrow(collection, "new_product");

    try
    {
      Assert.assertEquals(created.getOid(), Product.find(collection, "new_product").getOid());
    }
    finally
    {
      created.delete();
    }
  }

  @Test(expected = DuplicateDataException.class)
  @Request
  public void testCreateIfNotExistOrThrowWhenExists()
  {
    Product.createIfNotExistOrThrow(collection, product.getProductName());
  }

  @Test
  @Request
  public void testAddDocuments()
  {
    Product created = Product.createIfNotExist(collection, "new_product");

    try
    {
      Assert.assertEquals(0, created.getDocuments().size());

      created.addDocuments(Arrays.asList(source, target));

      List<String> oids = created.getDocuments().stream().map(d -> d.getOid()).collect(Collectors.toList());

      Assert.assertEquals(2, oids.size());
      Assert.assertTrue(oids.contains(source.getOid()));
      Assert.assertTrue(oids.contains(target.getOid()));
    }
    finally
    {
      // Only remove the links, the documents belong to the test data
      created.clear();
      created.delete();
    }
  }

  /*
   * Deleting
   */

  @Test
  @Request
  public void testDeleteKeepingS3Files()
  {
    String key = target.getS3location();

    product.delete(false);

    Assert.assertNull(Product.get(product.getOid()));
    Assert.assertNull(Document.get(target.getOid()));

    // The files are left in S3
    Mockito.verify(remoteFileService, Mockito.never()).deleteObjects(ArgumentMatchers.eq(key), ArgumentMatchers.any());

    product = null;
  }

  @Test
  @Request
  public void testDeleteRemovesS3Files()
  {
    String key = target.getS3location();

    product.delete(true);

    Mockito.verify(remoteFileService).deleteObjects(ArgumentMatchers.eq(key), ArgumentMatchers.any());

    product = null;
  }

  @Test
  @Request
  public void testDeleteLocked()
  {
    product.setLocked(true);
    product.apply();

    try
    {
      product.delete();

      Assert.fail("A locked product was deleted");
    }
    catch (GenericException e)
    {
      // Expected
    }

    Assert.assertNotNull(Product.get(product.getOid()));
  }

  @Test
  @Request
  public void testDeletePrimaryMovesPrimary()
  {
    Product second = Product.createIfNotExist(collection, "second_product");
    second.setPrimary(false);
    second.apply();

    Assert.assertTrue(product.isPrimary());

    product.delete();
    product = null;

    // The remaining product becomes the primary product
    Assert.assertTrue(Product.get(second.getOid()).isPrimary());
  }

  /*
   * Locking
   */

  @Test
  public void testToggleLockByAdmin()
  {
    // The Area51 admin inherits the admin role rather than having it directly
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Product product = Product.get(this.product.getOid());
      product.toggleLock();

      Product locked = Product.get(product.getOid());

      Assert.assertTrue(locked.isLocked());
      Assert.assertEquals(Area51DataSet.USER_ADMIN.getServerObject().getOid(), locked.getLockedByOid());

      // Toggling again unlocks it
      locked.toggleLock();

      Assert.assertFalse(Product.get(product.getOid()).isLocked());
    });
  }

  @Test
  public void testToggleLockByOwner()
  {
    setCollectionOwner(Area51DataSet.USER_STANDARD);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Product.get(this.product.getOid()).toggleLock();

      Assert.assertTrue(Product.get(this.product.getOid()).isLocked());
    });
  }

  @Test
  public void testToggleLockByOtherUser()
  {
    setCollectionOwner(Area51DataSet.USER_ADMIN);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      try
      {
        Product.get(this.product.getOid()).toggleLock();

        Assert.fail("A user locked a product of a component they do not own");
      }
      catch (GenericException e)
      {
        // Expected
      }
    });

    Assert.assertFalse(getProduct(this.product.getOid()).isLocked());
  }

  @Test(expected = GenericException.class)
  @Request
  public void testToggleLockWithoutSession()
  {
    product.toggleLock();
  }

  /*
   * Publishing
   */

  @Test
  @Request
  public void testTogglePublishedLocked()
  {
    product.setLocked(true);
    product.apply();

    try
    {
      product.togglePublished();

      Assert.fail("A locked product was published");
    }
    catch (GenericException e)
    {
      // Expected
    }

    Assert.assertFalse(Product.get(product.getOid()).isPublished());
  }

  @Test
  @Request
  public void testTogglePublishedPrivateCollection()
  {
    collection.setIsPrivate(true);
    collection.apply(false);

    try
    {
      product.togglePublished();

      Assert.fail("A product of a private collection was published");
    }
    catch (GenericException e)
    {
      // Expected
    }

    Assert.assertFalse(Product.get(product.getOid()).isPublished());
  }

  @Test
  @Request
  public void testToggleUnpublished()
  {
    product.togglePublished();

    Mockito.clearInvocations(remoteFileService);

    Product.get(product.getOid()).togglePublished();

    Assert.assertFalse(Product.get(product.getOid()).isPublished());

    // The documents are removed from the public bucket
    Mockito.verify(remoteFileService).deleteObject(ArgumentMatchers.eq(target.getS3location()), ArgumentMatchers.anyString());
  }

  /*
   * Metadata
   */

  @Test
  @Request
  public void testGetMetadata()
  {
    Optional<CollectionMetadata> metadata = product.getMetadata();

    Assert.assertTrue(metadata.isPresent());
    Assert.assertEquals(collection.getMetadata().get().getOid(), metadata.get().getOid());
  }

  @Test
  @Request
  public void testGetMetadataWhenMissing()
  {
    Product created = Product.createIfNotExist(collection, "new_product");

    try
    {
      // Product.createIfNotExist does not link the metadata
      Assert.assertFalse(created.getMetadata().isPresent());
      Assert.assertFalse(created.isMultiSpectral());
      Assert.assertFalse(created.isThermal());
    }
    finally
    {
      created.delete();
    }
  }

  @Test
  @Request
  public void testSensorTypeFlags()
  {
    // The RGB sensor
    Assert.assertFalse(product.isMultiSpectral());
    Assert.assertFalse(product.isThermal());
  }

  @Test
  @Request
  public void testIsMultiSpectral()
  {
    CollectionMetadata metadata = collection.getMetadata().get();
    metadata.setFormat(CollectionFormat.STILL_MULTISPECTRAL);
    metadata.apply();

    Assert.assertTrue(product.isMultiSpectral());
    Assert.assertFalse(product.isThermal());
  }

  @Test
  @Request
  public void testIsThermal()
  {
    CollectionMetadata metadata = collection.getMetadata().get();
    metadata.setFormat(CollectionFormat.STILL_RADIOMETRIC);
    metadata.apply();

    Assert.assertTrue(product.isThermal());
    Assert.assertFalse(product.isMultiSpectral());
  }

  /*
   * Bounding box
   */

  @Test
  @Request
  public void testGetBoundingBoxFailureCount()
  {
    product.setValue(Product.BOUNDINGBOX, null);
    Assert.assertEquals(0, product.getBoundingBoxFailureCount());

    // A valid bounding box
    product.setValue(Product.BOUNDINGBOX, "[1.0,2.0,3.0,4.0]");
    Assert.assertEquals(-1, product.getBoundingBoxFailureCount());
    Assert.assertEquals("[1.0,2.0,3.0,4.0]", product.getBoundingBoxInternal());

    product.setValue(Product.BOUNDINGBOX, new JSONObject().put("FailureCount", 2).toString());
    Assert.assertEquals(2, product.getBoundingBoxFailureCount());

    product.setValue(Product.BOUNDINGBOX, new JSONObject().toString());
    Assert.assertEquals(0, product.getBoundingBoxFailureCount());

    // Anything which can not be read counts as no attempts
    product.setValue(Product.BOUNDINGBOX, "not json");
    Assert.assertEquals(0, product.getBoundingBoxFailureCount());
  }

  @Test
  @Request
  public void testGetBoundingBoxAfterTooManyFailures()
  {
    product.setValue(Product.BOUNDINGBOX, new JSONObject().put("FailureCount", 4).toString());

    // It is not calculated again
    Assert.assertNull(product.getBoundingBox());
    Mockito.verify(remoteFileService, Mockito.never()).getBoundingBox(ArgumentMatchers.any(), ArgumentMatchers.any());
  }

  /*
   * All zip and refreshing documents
   */

  @Test
  @Request
  public void testHasAllZip()
  {
    // The ODM run of the test collection has no all zip
    Assert.assertFalse(product.hasAllZip());

    Product created = Product.createIfNotExist(Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject(), "mission_product");

    try
    {
      // Only the products of a collection have an all zip
      Assert.assertFalse(created.hasAllZip());
    }
    finally
    {
      created.delete();
    }
  }

  @Test
  @Request
  public void testRefreshDocumentsWithoutAllZip() throws InterruptedException
  {
    Mockito.clearInvocations(remoteFileService);

    product.refreshDocuments();

    // Without an all zip there is nothing to download
    Mockito.verify(remoteFileService, Mockito.never()).download(ArgumentMatchers.anyString());
    Mockito.verify(remoteFileService, Mockito.never()).download(ArgumentMatchers.anyString(), ArgumentMatchers.any(java.io.File.class));
  }

  @Test
  @Request
  public void testRefreshAllDocumentsWithoutAllZip() throws InterruptedException
  {
    Mockito.clearInvocations(remoteFileService);

    Product.refreshAllDocuments();

    Mockito.verify(remoteFileService, Mockito.never()).download(ArgumentMatchers.anyString());
    Mockito.verify(remoteFileService, Mockito.never()).download(ArgumentMatchers.anyString(), ArgumentMatchers.any(java.io.File.class));
  }

  /*
   * Helpers for the tests above
   */

  private static void unlockAndDelete(Product product)
  {
    Product current = Product.get(product.getOid());
    current.setLocked(false);
    current.apply();
    current.delete();
  }

  @Request
  private static void setCollectionOwner(TestUserInfo user)
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setOwner(user.getServerObject());
    collection.apply(false);
  }

  @Request
  private static Product getProduct(String oid)
  {
    return Product.get(oid);
  }

  @Test
  @Request
  public void testClear()
  {
    product.clear();

    Assert.assertEquals(0, product.getGeneratedFromDocuments().size());
    Assert.assertEquals(0, product.getDocuments().size());
    Assert.assertNull(Document.get(target.getOid()));
    Assert.assertNotNull(Document.get(source.getOid()));
  }

  @Test
  @Request
  public void testCalculateBoundingBox()
  {
    BBoxView bbox = product.calculateBoundingBox();

    Assert.assertNotNull(bbox);
  }

  @Test
  @Request
  public void testUpdateBoundingBox()
  {
    product.updateBoundingBox(true);

    Assert.assertNotNull(product.getBoundingBox());
    Assert.assertEquals("[-180,180,-90,90]", product.getBoundingBox());
  }

  @Test
  @Request
  public void testGetEnvelope()
  {
    product.updateBoundingBox(true);
    Envelope envelope = product.getEnvelope();

    Assert.assertNotNull(envelope);
    Assert.assertEquals(180, envelope.getMaxX(), 0);
    Assert.assertEquals(-180, envelope.getMinX(), 0);
    Assert.assertEquals(90, envelope.getMaxY(), 0);
    Assert.assertEquals(-90, envelope.getMinY(), 0);
  }

  @Test
  @Request
  public void testIsPublished_False()
  {
    Assert.assertFalse(product.isPublished());
  }

  @Test
  @Request
  public void testIsPublished_True()
  {
    product.setPublished(true);

    Assert.assertTrue(product.isPublished());
  }

  @Test
  @Request
  public void testGetAllZip()
  {
    SiteObject result = product.getAllZip();
    ;

    Assert.assertNotNull(result);
  }

  @Test
  @Request
  public void testDownloadAllZip()
  {
    RemoteFileObject result = product.downloadAllZip();

    Assert.assertNotNull(result);
  }

  @Test
  @Request
  public void testTogglePublished()
  {
    product.togglePublished();

    // On publish the data should be copied over to the public bucket
    // The stac items needs to be removed from the private bucket and
    // put into the public bucket as well as updating the asset urls
    Mockito.verify(remoteFileService, Mockito.times(3)).copyObject(ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    Mockito.verify(remoteFileService).removeStacItem(ArgumentMatchers.any());
    Mockito.verify(remoteFileService).putStacItem(ArgumentMatchers.any());
  }

  @Test
  @Request
  public void testCalculateKeys()
  {
    Assert.assertNull(product.getImageKey());

    product.calculateKeys(Arrays.asList(collection));

    Assert.assertNotNull(product.getImageKey());
  }

  @Test
  @Request
  public void testGetMappableOrtho()
  {
    Assert.assertTrue(product.getMappableOrtho().isPresent());
  }

  @Test
  @Request
  public void testGetMappableDem()
  {
    Assert.assertFalse(product.getMappableDEM().isPresent());
  }

  @Test
  @Request
  public void testGetOrthoPng()
  {
    Assert.assertTrue(product.getOrthoPng().isPresent());
  }

  @Test
  @Request
  public void testGetMappableDocuments()
  {
    Assert.assertEquals(1, product.getMappableDocuments().size());
  }

  @Test
  @Request
  public void testGetProducts()
  {
    Assert.assertEquals(1, Product.getProducts().size());
  }

  @Test
  @Request
  public void testToStacItem()
  {
    UAV uav = collection.getUav();
    Sensor sensor = collection.getSensor();

    StacItem item = product.toStacItem();

    Assert.assertEquals(product.getOid(), item.getId());
    Assert.assertEquals(product.getPublished(), item.isPublished());
    Assert.assertEquals(product.getEnvelope(), item.getBbox());

    Properties properties = item.getProperties();
    Assert.assertEquals(collection.getCollectionDate(), properties.getDatetime());
    Assert.assertEquals(collection.getName(), properties.getTitle());
    Assert.assertEquals(collection.getName(), properties.getCollection());
    Assert.assertEquals(collection.getDescription(), properties.getDescription());
    Assert.assertEquals(sensor.getName(), properties.getSensor());
    Assert.assertEquals(uav.getPlatform().getName(), properties.getPlatform());
    Assert.assertEquals(uav.getFaaNumber(), properties.getFaaNumber());
    Assert.assertEquals(uav.getSerialNumber(), properties.getSerialNumber());
    Assert.assertEquals(Area51DataSet.SITE_AREA_51.getName(), properties.getSite());
    Assert.assertEquals(Area51DataSet.PROJECT_DREAMLAND.getName(), properties.getProject());
    Assert.assertEquals(Area51DataSet.MISSION_HAVE_DOUGHNUT.getName(), properties.getMission());

    Map<String, Asset> assets = item.getAssets();

    Assert.assertEquals(3, assets.size());

    List<StacLink> links = item.getLinks();

    Assert.assertEquals(1, links.size());
  }

}
