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
package gov.geoplatform.uasdm.remote;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedList;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.facade.RemoteFileFacade;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Document;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.mock.MockRemoteFileMetadata;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.StacItem;
import gov.geoplatform.uasdm.processing.InMemoryMonitor;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.view.SiteObject;

/**
 * Checks that each RemoteFileFacade method passes its arguments through to the
 * remote file service, and makes no other calls. TestDataSet clears the calls
 * made while setting up the test data.
 */
public class RemoteFileFacadeTest extends Area51DataTest
{
  private Product    product;

  private Collection collection;

  private Document   target;

  @Override
  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    product = collection.getProducts().get(0);
    target = Area51DataSet.ORTHO_DOCUMENT.getServerObject();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    if (product != null)
    {
      product.delete();
    }

    testData.tearDownInstanceData();
  }

  @Test
  @Request
  public void testDownload() throws Exception
  {
    File tempFile = File.createTempFile("test", ".JPG");
    tempFile.deleteOnExit();

    RemoteFileFacade.download("test.JPG", tempFile);

    verify(remoteFileService).download("test.JPG", tempFile);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testProxy()
  {
    RemoteFileFacade.proxy("test.JPG");

    verify(remoteFileService).proxy("test.JPG");
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testDownloadByKey()
  {
    RemoteFileFacade.download("test.JPG");

    verify(remoteFileService).download("test.JPG");
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testDownloadRange()
  {
    String range = "Range: bytes=0-499";
    RemoteFileFacade.download("test.JPG", range);

    verify(remoteFileService).download("test.JPG", range);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testCreateFolder()
  {
    RemoteFileFacade.createFolder("site/");

    verify(remoteFileService).createFolder("site/");
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testCopyObject()
  {
    String sourceKey = "source/test.JPG";
    String sourceBucket = AppProperties.getBucketName();
    String targetKey = "target/test.JPG";
    String targetBucket = AppProperties.getPublicBucketName();

    RemoteFileFacade.copyObject(sourceKey, sourceBucket, targetKey, targetBucket);

    verify(remoteFileService).copyObject(sourceKey, sourceBucket, targetKey, targetBucket);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testDeleteObject()
  {
    String key = "source/test.JPG";

    RemoteFileFacade.deleteObject(key);

    verify(remoteFileService).deleteObject(key);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testDeleteObjectWithBucket()
  {
    String key = "source/test.JPG";
    String bucket = AppProperties.getBucketName();

    RemoteFileFacade.deleteObject(key, bucket);

    verify(remoteFileService).deleteObject(key, bucket);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testDeleteObjects()
  {
    String key = "source/test.JPG";

    RemoteFileFacade.deleteObjects(key);

    verify(remoteFileService).deleteObjects(key);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testDeleteObjectsWithBucket()
  {
    String key = "source/test.JPG";
    String bucket = AppProperties.getBucketName();

    RemoteFileFacade.deleteObjects(key, bucket);

    verify(remoteFileService).deleteObjects(key, bucket);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testGetSiteObjects()
  {
    LinkedList<SiteObject> items = new LinkedList<SiteObject>();
    RemoteFileFacade.getSiteObjects(collection, ImageryComponent.RAW, items, 1L, 20L);

    verify(remoteFileService).getSiteObjects(collection, ImageryComponent.RAW, items, 1L, 20L);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testUploadFile() throws IOException
  {
    File tempFile = File.createTempFile("test", ".JPG");
    tempFile.deleteOnExit();
    String key = ImageryComponent.RAW + "/" + "test.JPG";
    InMemoryMonitor monitor = new InMemoryMonitor();

    RemoteFileFacade.uploadFile(tempFile, key, monitor);

    verify(remoteFileService).uploadFile(tempFile, key, monitor);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testUploadStream() throws IOException
  {
    String key = ImageryComponent.RAW + "/" + "test.JPG";
    MockRemoteFileMetadata metadata = new MockRemoteFileMetadata();

    try (InputStream stream = this.getClass().getResourceAsStream("/raw/DJI_0583.jpeg"))
    {
      RemoteFileFacade.uploadFile(key, metadata, stream);

      verify(remoteFileService).putFile(key, metadata, stream);
      verifyNoMoreInteractions(remoteFileService);
    }
  }

  @Test
  @Request
  public void testCalculateSize()
  {
    Long size = RemoteFileFacade.calculateSize(collection);

    Assert.assertEquals(Long.valueOf(1L), size);

    verify(remoteFileService).calculateSize(collection);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testUploadDirectory() throws Exception
  {
    String key = ImageryComponent.RAW;
    InMemoryMonitor monitor = new InMemoryMonitor();

    File directory = new File(this.getClass().getResource("/raw").toURI());

    RemoteFileFacade.uploadDirectory(directory, key, monitor, false);

    verify(remoteFileService).uploadDirectory(directory, key, monitor, false);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testUploadDirectoryWithBucket() throws Exception
  {
    String key = ImageryComponent.RAW;
    String bucket = AppProperties.getBucketName();
    InMemoryMonitor monitor = new InMemoryMonitor();

    File directory = new File(this.getClass().getResource("/raw").toURI());

    RemoteFileFacade.uploadDirectory(directory, key, bucket, monitor, false);

    verify(remoteFileService).uploadDirectory(directory, key, bucket, monitor, false);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testObjectExists()
  {
    String key = ImageryComponent.RAW + "/test.JPG";

    Assert.assertFalse(RemoteFileFacade.objectExists(key));

    verify(remoteFileService).objectExists(key);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testPutStacItem()
  {
    StacItem item = product.toStacItem();

    // Only check the call made by the facade
    clearInvocations(remoteFileService);

    RemoteFileFacade.putStacItem(item);

    verify(remoteFileService).putStacItem(item);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testRemoveStacItem()
  {
    RemoteFileFacade.removeStacItem(product);

    verify(remoteFileService).removeStacItem(product);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testGetStacItem()
  {
    StacItem item = RemoteFileFacade.getStacItem(product);

    // Parsed from the stac_item.json test resource returned by the mock
    Assert.assertNotNull(item);

    verify(remoteFileService).getStacItem(product);
    verifyNoMoreInteractions(remoteFileService);
  }

  @Test
  @Request
  public void testGetBoundingBox()
  {
    Assert.assertNotNull(RemoteFileFacade.getBoundingBox(product, target));

    verify(remoteFileService).getBoundingBox(product, target);
    verifyNoMoreInteractions(remoteFileService);
  }
}
