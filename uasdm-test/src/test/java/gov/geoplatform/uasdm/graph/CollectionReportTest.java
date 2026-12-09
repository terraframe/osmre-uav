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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvException;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.bus.CollectionReport;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.processing.report.CollectionReportTask;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.CollectionReportQueue;
import net.geoprism.GeoprismUser;

/**
 * Saving the test data queues {@link CollectionReportTask}s which update the
 * report on a background thread. The set up waits for that queue to drain so
 * those tasks cannot overwrite the values the tests set and check.
 *
 * The tests which call an update method change the source object in memory
 * without applying it, so no further background tasks are queued.
 */
public class CollectionReportTest extends Area51DataTest
{
  @Before
  public void setUp()
  {
    testData.setUpInstanceData();

    CollectionReportQueue.drain();
  }

  @After
  public void tearDown()
  {
    testData.tearDownInstanceData();
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<CollectionReport> page = CollectionReport.page(new JSONObject());

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSizeLimit()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("rows", 2);
    criteria.put("first", 2);

    Page<CollectionReport> page = CollectionReport.page(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(2), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(2), page.getPageSize());
    Assert.assertEquals(0, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSort()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("sortField", CollectionReport.COLLECTIONNAME);
    criteria.put("sortOrder", 0);

    Page<CollectionReport> page = CollectionReport.page(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getName(), page.getResults().get(0).getCollectionName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", CollectionReport.COLLECTIONNAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", CollectionReport.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<CollectionReport> page = CollectionReport.page(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getName(), page.getResults().get(0).getCollectionName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", Area51DataSet.COLLECTION_FISHBED.getName());
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(CollectionReport.COLLECTIONNAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<CollectionReport> page = CollectionReport.page(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getName(), page.getResults().get(0).getCollectionName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", Area51DataSet.COLLECTION_FISHBED.getName());
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(CollectionReport.COLLECTIONNAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<CollectionReport> page = CollectionReport.page(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getName(), page.getResults().get(0).getCollectionName());
  }

  @Test
  @Request
  public void testExportCSVWithSort() throws IOException, CsvException
  {
    CollectionReport report = this.get();

    JSONObject criteria = new JSONObject();
    criteria.put("sortField", CollectionReport.COLLECTIONNAME);
    criteria.put("sortOrder", 0);

    try (InputStream istream = CollectionReport.exportCSV(criteria))
    {
      Assert.assertNotNull(istream);

      try (CSVReader reader = new CSVReader(new InputStreamReader(istream)))
      {

        List<String[]> lines = reader.readAll();

        Assert.assertEquals(2, lines.size());

        String[] line = lines.get(1);

        int col = 0;

        Assert.assertEquals(report.getCollectionName(), line[col++]);
        Assert.assertEquals(report.getUserName(), line[col++]);
        Assert.assertNotNull(line[col++]);
        Assert.assertEquals(report.getMissionName(), line[col++]);
        Assert.assertEquals(report.getProjectName(), line[col++]);
        Assert.assertEquals(report.getSiteName(), line[col++]);
        Assert.assertNotNull(line[col++]);
        Assert.assertNotNull(line[col++]);
        Assert.assertEquals(report.getBureauName(), line[col++]);
        Assert.assertEquals(report.getPlatformName(), line[col++]);
        Assert.assertEquals(report.getSensorName(), line[col++]);
        Assert.assertEquals(report.getFaaIdNumber(), line[col++]);
        Assert.assertEquals(report.getSerialNumber(), line[col++]);
        Assert.assertEquals(report.getRawImagesCount().toString(), line[col++]);
        Assert.assertEquals(report.getErosMetadataComplete().toString(), line[col++]);
        Assert.assertEquals(report.getVideo().toString(), line[col++]);
        Assert.assertEquals(report.getAllStorageSize().toString(), line[col++]);
        Assert.assertEquals(report.getDownloadCounts().toString(), line[col++]);
        Assert.assertNotNull(line[col++]);
        Assert.assertNotNull(line[col++]);
      }
    }

  }

  @Test
  @Request
  public void testExportCSVWithMultiSort() throws IOException, CsvException
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", CollectionReport.COLLECTIONNAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", CollectionReport.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    try (InputStream istream = CollectionReport.exportCSV(criteria))
    {
      Assert.assertNotNull(istream);

      CSVReader reader = new CSVReader(new InputStreamReader(istream));

      List<String[]> lines = reader.readAll();

      Assert.assertEquals(2, lines.size());
    }
  }

  @Test
  @Request
  public void testExportCSVWithContainsFilter() throws IOException, CsvException
  {
    JSONObject filter = new JSONObject();
    filter.put("value", Area51DataSet.COLLECTION_FISHBED.getName());
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(CollectionReport.COLLECTIONNAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    try (InputStream istream = CollectionReport.exportCSV(criteria))
    {
      Assert.assertNotNull(istream);

      CSVReader reader = new CSVReader(new InputStreamReader(istream));

      List<String[]> lines = reader.readAll();

      Assert.assertEquals(2, lines.size());
    }
  }

  @Test
  @Request
  public void testExportCSVWithEqualsFilter() throws IOException, CsvException
  {
    JSONObject filter = new JSONObject();
    filter.put("value", Area51DataSet.COLLECTION_FISHBED.getName());
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(CollectionReport.COLLECTIONNAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    try (InputStream istream = CollectionReport.exportCSV(criteria))
    {
      Assert.assertNotNull(istream);

      CSVReader reader = new CSVReader(new InputStreamReader(istream));

      List<String[]> lines = reader.readAll();

      Assert.assertEquals(2, lines.size());
    }
  }

  @Test
  @Request
  public void testToJSON()
  {
    CollectionReport report = this.get();
    JSONObject object = report.toJSON();

    Assert.assertNotNull(object);
    Assert.assertEquals(report.getUserName(), object.getString(CollectionReport.USERNAME));
    Assert.assertEquals(report.getBureauName(), object.getString(CollectionReport.BUREAUNAME));
    Assert.assertEquals(report.getSiteName(), object.getString(CollectionReport.SITENAME));
    Assert.assertEquals(report.getProjectName(), object.getString(CollectionReport.PROJECTNAME));
    Assert.assertEquals(report.getMissionName(), object.getString(CollectionReport.MISSIONNAME));
    Assert.assertEquals(report.getValue(CollectionReport.COLLECTION), object.getString(CollectionReport.COLLECTION));
    Assert.assertEquals(report.getCollectionName(), object.getString(CollectionReport.COLLECTIONNAME));
    Assert.assertNotNull(object.getString(CollectionReport.COLLECTIONDATE));
    Assert.assertEquals(report.getSerialNumber(), object.getString(CollectionReport.SERIALNUMBER));
    Assert.assertEquals(report.getPlatformName(), object.getString(CollectionReport.PLATFORMNAME));
    Assert.assertEquals(report.getSensorName(), object.getString(CollectionReport.SENSORNAME));
    Assert.assertEquals(report.getFaaIdNumber(), object.getString(CollectionReport.FAAIDNUMBER));
    Assert.assertEquals(report.getSerialNumber(), object.getString(CollectionReport.SERIALNUMBER));
    // Assert.assertEquals(report.getOdmProcessing(),
    // object.getString(CollectionReport.ODMPROCESSING));
    Assert.assertEquals(report.getErosMetadataComplete(), Boolean.valueOf(object.getBoolean(CollectionReport.EROSMETADATACOMPLETE)));
    Assert.assertEquals(report.getRawImagesCount(), Integer.valueOf(object.getInt(CollectionReport.RAWIMAGESCOUNT)));
    Assert.assertEquals(report.getVideo(), Boolean.valueOf(object.getBoolean(CollectionReport.VIDEO)));
    // Assert.assertEquals(report.getOrthomosaic(),
    // Boolean.valueOf(object.getBoolean(CollectionReport.ORTHOMOSAIC)));
    // Assert.assertEquals(report.getPointCloud(),
    // Boolean.valueOf(object.getBoolean(CollectionReport.POINTCLOUD)));
    // Assert.assertEquals(report.getHillshade(),
    // Boolean.valueOf(object.getBoolean(CollectionReport.HILLSHADE)));
    // Assert.assertEquals(report.getProductsShared(),
    // Boolean.valueOf(object.getBoolean(CollectionReport.PRODUCTSSHARED)));
    // Assert.assertEquals(report.getValue(CollectionReport.PRODUCT),
    // object.getString(CollectionReport.PRODUCT));
    Assert.assertEquals(report.getExists(), Boolean.valueOf(object.getBoolean(CollectionReport.EXISTS)));
    Assert.assertEquals(report.getDownloadCounts(), Long.valueOf(object.getLong(CollectionReport.DOWNLOADCOUNTS)));
    Assert.assertFalse(object.has(CollectionReport.DELETEDATE));
    Assert.assertNotNull(object.getString(CollectionReport.CREATEDATE));
  }

  @Test
  @Request
  public void testCreate()
  {
    // The report is created when the collection is applied in the set up,
    // before the collection has metadata, so it has no UAV, sensor or platform
    CollectionReport report = this.get();

    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getName(), report.getCollectionName());
    Assert.assertEquals(Area51DataSet.MISSION_HAVE_DOUGHNUT.getName(), report.getMissionName());
    Assert.assertEquals(Area51DataSet.PROJECT_DREAMLAND.getName(), report.getProjectName());
    Assert.assertEquals(Area51DataSet.SITE_AREA_51.getName(), report.getSiteName());
    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getServerObject().getOid(), report.getCollection().getOid());
    Assert.assertEquals(Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject().getOid(), report.getMission().getOid());
    Assert.assertEquals(Area51DataSet.PROJECT_DREAMLAND.getServerObject().getOid(), report.getProject().getOid());
    Assert.assertEquals(Area51DataSet.SITE_AREA_51.getServerObject().getOid(), report.getSite().getOid());
    Assert.assertEquals(Area51DataSet.ORGANIZATION.getServerObject().getDisplayLabel().getValue(), report.getBureauName());
    Assert.assertTrue(report.getExists());
    Assert.assertNull(report.getDeleteDate());
    Assert.assertNotNull(report.getGeometry());
  }

  @Test
  @Request
  public void testGetForCollection()
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    List<CollectionReport> reports = CollectionReport.getForCollection(collection);

    Assert.assertEquals(1, reports.size());
    Assert.assertEquals(collection.getOid(), reports.get(0).getCollection().getOid());
  }

  @Test
  @Request
  public void testUpdateCollection()
  {
    // Collection dates are stored without a time
    Calendar calendar = Calendar.getInstance();
    calendar.clear();
    calendar.set(2020, Calendar.JUNE, 15);

    Date date = calendar.getTime();

    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setName("Updated_Collection");
    collection.setCollectionDate(date);
    collection.setMetadataUploaded(true);

    CollectionReport.update(collection);

    CollectionReport report = this.get();

    Assert.assertEquals("Updated_Collection", report.getCollectionName());
    Assert.assertEquals(date, report.getCollectionDate());
    Assert.assertTrue(report.getErosMetadataComplete());
  }

  @Test
  @Request
  public void testUpdateMission()
  {
    Mission mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
    mission.setName("Updated_Mission");

    CollectionReport.update(mission);

    Assert.assertEquals("Updated_Mission", this.get().getMissionName());
  }

  @Test
  @Request
  public void testUpdateProject()
  {
    Project project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();
    project.setName("Updated_Project");

    CollectionReport.update(project);

    Assert.assertEquals("Updated_Project", this.get().getProjectName());
  }

  @Test
  @Request
  public void testUpdateSite()
  {
    Site site = (Site) Area51DataSet.SITE_AREA_51.getServerObject();
    site.setName("Updated_Site");

    CollectionReport.update(site);

    CollectionReport report = this.get();

    Assert.assertEquals("Updated_Site", report.getSiteName());
    Assert.assertEquals(site.getGeoPoint(), report.getGeometry());
  }

  @Test
  @Request
  public void testUpdateComponentWithCollection()
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setName("Updated_Collection");

    CollectionReport.update((UasComponentIF) collection);

    Assert.assertEquals("Updated_Collection", this.get().getCollectionName());
  }

  @Test
  @Request
  public void testUpdateComponentWithMission()
  {
    UasComponent mission = Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
    mission.setName("Updated_Mission");

    CollectionReport.update((UasComponentIF) mission);

    Assert.assertEquals("Updated_Mission", this.get().getMissionName());
  }

  @Test
  @Request
  public void testUpdateComponentWithProject()
  {
    UasComponent project = Area51DataSet.PROJECT_DREAMLAND.getServerObject();
    project.setName("Updated_Project");

    CollectionReport.update((UasComponentIF) project);

    Assert.assertEquals("Updated_Project", this.get().getProjectName());
  }

  @Test
  @Request
  public void testUpdateComponentWithSite()
  {
    UasComponent site = Area51DataSet.SITE_AREA_51.getServerObject();
    site.setName("Updated_Site");

    CollectionReport.update((UasComponentIF) site);

    Assert.assertEquals("Updated_Site", this.get().getSiteName());
  }

  @Test
  @Request
  public void testUpdateUAV()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();

    this.linkEquipment();

    uav.setFaaNumber("faa-new");
    uav.setSerialNumber("serial-new");

    CollectionReport.update(uav);

    CollectionReport report = this.get();

    Assert.assertEquals("faa-new", report.getFaaIdNumber());
    Assert.assertEquals("serial-new", report.getSerialNumber());
  }

  @Test
  @Request
  public void testUpdateSensor()
  {
    Sensor sensor = Area51DataSet.SENSOR.getServerObject();

    this.linkEquipment();

    sensor.setName("Updated_Sensor");

    CollectionReport.update(sensor);

    Assert.assertEquals("Updated_Sensor", this.get().getSensorName());
  }

  @Test
  @Request
  public void testUpdatePlatform()
  {
    Platform platform = Area51DataSet.PLATFORM.getServerObject();

    this.linkEquipment();

    platform.setName("Updated_Platform");

    CollectionReport.update(platform);

    Assert.assertEquals("Updated_Platform", this.get().getPlatformName());
  }

  @Test
  @Request
  public void testUpdateDocument()
  {
    this.modify(report -> {
      report.setRawImagesCount(0);
      report.setVideo(true);
    });

    CollectionReport.update(Area51DataSet.COLLECTION_FISHBED.getServerObject(), Area51DataSet.RAW_DOCUMENT.getServerObject());

    CollectionReport report = this.get();

    // RAW_DOCUMENT is the collection's only raw document, and it has no video
    Assert.assertEquals(Integer.valueOf(1), report.getRawImagesCount());
    Assert.assertFalse(report.getVideo());
  }

  @Test
  @Request
  public void testUpdateProduct()
  {
    this.modify(report -> report.setNumberOfProducts(-1));

    CollectionReport.update(Area51DataSet.PRODUCT.getServerObject());

    Integer expected = Area51DataSet.COLLECTION_FISHBED.getServerObject().getNumberOfProductArtifacts();

    Assert.assertEquals(expected, this.get().getNumberOfProducts());
  }

  @Test
  @Request
  public void testUpdateProductCount()
  {
    this.modify(report -> report.setNumberOfProducts(-1));

    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    CollectionReport.updateProductCount(collection);

    Assert.assertEquals(collection.getNumberOfProductArtifacts(), this.get().getNumberOfProducts());
  }

  @Test
  @Request
  public void testHandleDeleteProduct()
  {
    this.modify(report -> report.setNumberOfProducts(-1));

    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    CollectionReport.handleDeleteProduct(collection);

    Assert.assertEquals(collection.getNumberOfProductArtifacts(), this.get().getNumberOfProducts());
  }

  @Test
  @Request
  public void testUpdateActor()
  {
    GeoprismUser user = Area51DataSet.USER_ADMIN.getServerObject();

    this.modify(report -> {
      report.setActor(user);
      report.setUserName(user.getUsername());
    });

    user.setUsername("updated_user");

    CollectionReport.update(user);

    Assert.assertEquals("updated_user", this.get().getUserName());
  }

  @Test
  @Request
  public void testUpdateIncludeSize()
  {
    Mockito.when(this.remoteFileService.calculateSize(ArgumentMatchers.any())).thenReturn(5L);

    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setName("Updated_Collection");
    collection.setMetadataUploaded(true);

    CollectionReport.updateIncludeSize(collection);

    CollectionReport report = this.get();

    Assert.assertEquals(Long.valueOf(5L), report.getAllStorageSize());
    Assert.assertEquals("Updated_Collection", report.getCollectionName());
    Assert.assertTrue(report.getErosMetadataComplete());
  }

  @Test
  @Request
  public void testUpdateSize()
  {
    Mockito.when(this.remoteFileService.calculateSize(ArgumentMatchers.any())).thenReturn(5L);

    CollectionReport.updateSize(Area51DataSet.COLLECTION_FISHBED.getServerObject());

    Assert.assertEquals(Long.valueOf(5L), this.get().getAllStorageSize());
  }

  @Test
  @Request
  public void testUpdateDownloadCount()
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    Long initial = this.get().getDownloadCounts();

    CollectionReport.updateDownloadCount(collection);
    CollectionReport.updateDownloadCount(collection);

    Assert.assertEquals(Long.valueOf(initial + 2), this.get().getDownloadCounts());
  }

  @Test
  @Request
  public void testUpdateDownloadCountFromNull()
  {
    this.modify(report -> report.setDownloadCounts(null));

    CollectionReport.updateDownloadCount(Area51DataSet.COLLECTION_FISHBED.getServerObject());

    Assert.assertEquals(Long.valueOf(1L), this.get().getDownloadCounts());
  }

  @Test
  @Request
  public void testHandleDeleteCollection()
  {
    CollectionReport report = this.get();

    CollectionReport.handleDelete(Area51DataSet.COLLECTION_FISHBED.getServerObject());

    // The report is kept, but no longer references the collection
    Assert.assertEquals(0, CollectionReport.getForCollection(Area51DataSet.COLLECTION_FISHBED.getServerObject()).size());

    CollectionReport deleted = CollectionReport.get(report.getOid());

    Assert.assertNull(deleted.getCollection());
    Assert.assertNull(deleted.getMission());
    Assert.assertNull(deleted.getProject());
    Assert.assertNull(deleted.getSite());
    Assert.assertFalse(deleted.getExists());
    Assert.assertNotNull(deleted.getDeleteDate());

    // The names are kept for the report
    Assert.assertEquals(report.getCollectionName(), deleted.getCollectionName());
    Assert.assertNotNull(deleted.toJSON().getString(CollectionReport.DELETEDATE));
  }

  @Test
  @Request
  public void testHandleDeleteUAV()
  {
    this.linkEquipment();

    CollectionReport.handleDelete(Area51DataSet.UAV.getServerObject());

    CollectionReport report = this.get();

    Assert.assertNull(report.getUav());
    Assert.assertEquals(Area51DataSet.UAV.getFaaNumber(), report.getFaaIdNumber());
  }

  @Test
  @Request
  public void testHandleDeleteSensor()
  {
    this.linkEquipment();

    CollectionReport.handleDelete(Area51DataSet.SENSOR.getServerObject());

    CollectionReport report = this.get();

    Assert.assertNull(report.getSensor());
    Assert.assertEquals(Area51DataSet.SENSOR.getName(), report.getSensorName());
  }

  @Test
  @Request
  public void testHandleDeletePlatform()
  {
    this.linkEquipment();

    CollectionReport.handleDelete(Area51DataSet.PLATFORM.getServerObject());

    CollectionReport report = this.get();

    Assert.assertNull(report.getPlatform());
    Assert.assertEquals(Area51DataSet.PLATFORM.getName(), report.getPlatformName());
  }

  @Test
  @Request
  public void testHandleDeleteActor()
  {
    GeoprismUser user = Area51DataSet.USER_ADMIN.getServerObject();

    this.modify(report -> {
      report.setActor(user);
      report.setUserName(user.getUsername());
    });

    CollectionReport.handleDelete(user);

    CollectionReport report = this.get();

    Assert.assertNull(report.getActor());
    Assert.assertEquals(user.getUsername(), report.getUserName());
  }

  @Test
  @Request
  public void testToJSONStorageSizeAndLocation()
  {
    // Two gigabytes
    this.modify(report -> report.setAllStorageSize(2L * 1024 * 1024 * 1024));

    JSONObject object = this.get().toJSON();

    Assert.assertEquals("2.0000 GB", object.getString(CollectionReport.ALLSTORAGESIZE));
    Assert.assertEquals(1.5, object.getDouble("siteLatDecimalDegree"), 0.0001);
    Assert.assertEquals(1.5, object.getDouble("siteLongDecimalDegree"), 0.0001);
  }

  @Test
  @Request
  public void testToJSONWithoutStorageSizeOrLocation()
  {
    this.modify(report -> {
      report.setAllStorageSize(null);
      report.setGeometry(null);
    });

    JSONObject object = this.get().toJSON();

    Assert.assertFalse(object.has(CollectionReport.ALLSTORAGESIZE));
    Assert.assertFalse(object.has("siteLatDecimalDegree"));
    Assert.assertFalse(object.has("siteLongDecimalDegree"));
  }

  /**
   * Links the report to the test UAV, sensor and platform, as
   * {@link CollectionReport#create(gov.geoplatform.uasdm.model.CollectionIF)}
   * does for a collection with metadata
   */
  private void linkEquipment()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();
    Sensor sensor = Area51DataSet.SENSOR.getServerObject();
    Platform platform = Area51DataSet.PLATFORM.getServerObject();

    this.modify(report -> {
      report.setUav(uav);
      report.setFaaIdNumber(uav.getFaaNumber());
      report.setSerialNumber(uav.getSerialNumber());
      report.setSensor(sensor);
      report.setSensorName(sensor.getName());
      report.setPlatform(platform);
      report.setPlatformName(platform.getName());
    });
  }

  /**
   * Changes the collection's report and saves it
   */
  private void modify(Consumer<CollectionReport> consumer)
  {
    CollectionReport report = this.get();

    try
    {
      report.appLock();
      consumer.accept(report);
      report.apply();
    }
    finally
    {
      report.releaseAppLock();
    }
  }

  private CollectionReport get()
  {
    return CollectionReport.getForCollection(Area51DataSet.COLLECTION_FISHBED.getServerObject()).get(0);
  }
}
