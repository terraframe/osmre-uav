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

import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import com.runwaysdk.ProblemException;
import com.runwaysdk.dataaccess.cache.DataNotFoundException;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import net.geoprism.GeoprismUser;
import net.geoprism.GeoprismUserQuery;
import net.geoprism.registry.model.ServerOrganization;
import org.junit.Assert;

public class UAVTest extends Area51DataTest
{
  @Before
  public void setUp()
  {
    testData.setUpInstanceData();
  }

  @After
  public void tearDown()
  {
    testData.tearDownInstanceData();
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(1L), UAV.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<UAVPageView> page = UAV.getPage(new JSONObject());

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

    Page<UAVPageView> page = UAV.getPage(criteria);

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
    criteria.put("sortField", UAV.FAANUMBER);
    criteria.put("sortOrder", 0);

    Page<UAVPageView> page = UAV.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.UAV.getFaaNumber(), page.getResults().get(0).getUav().getFaaNumber());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", UAV.FAANUMBER);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", UAV.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<UAVPageView> page = UAV.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.UAV.getFaaNumber(), page.getResults().get(0).getUav().getFaaNumber());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", Area51DataSet.UAV.getFaaNumber());
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(UAV.FAANUMBER, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<UAVPageView> page = UAV.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.UAV.getFaaNumber(), page.getResults().get(0).getUav().getFaaNumber());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", Area51DataSet.UAV.getFaaNumber());
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(UAV.FAANUMBER, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<UAVPageView> page = UAV.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals(Area51DataSet.UAV.getFaaNumber(), page.getResults().get(0).getUav().getFaaNumber());
  }

  @Test
  @Request
  public void testToJSON()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();
    JSONObject object = uav.toJSON();

    Assert.assertNotNull(object);
    Assert.assertEquals(uav.getOid(), object.getString(UAV.OID));
    Assert.assertEquals(uav.getFaaNumber(), object.getString(UAV.FAANUMBER));
    Assert.assertEquals(uav.getSerialNumber(), object.getString(UAV.SERIALNUMBER));
    Assert.assertEquals(uav.getDescription(), object.getString(UAV.DESCRIPTION));
    Assert.assertEquals(uav.getPlatform().getOid(), object.getString(UAV.PLATFORM));
    Assert.assertEquals(uav.getBureau().getOid(), object.getString(UAV.BUREAU));
    Assert.assertEquals(uav.getSeq(), Long.valueOf(object.getLong(UAV.SEQ)));
  }

  @Test
  @Request
  public void testToView()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();
    Platform platform = Area51DataSet.PLATFORM.getServerObject();
    PlatformType platformType = platform.getPlatformType();
    PlatformManufacturer manufacturer = platform.getManufacturer();

    JSONObject object = uav.toView();

    Assert.assertNotNull(object);
    Assert.assertEquals(uav.getOid(), object.getString(UAV.OID));
    Assert.assertEquals(uav.getFaaNumber(), object.getString(UAV.FAANUMBER));
    Assert.assertEquals(uav.getSerialNumber(), object.getString(UAV.SERIALNUMBER));
    Assert.assertEquals(platform.getName(), object.getString(Platform.NAME));
    Assert.assertEquals(platformType.getName(), object.getString(Platform.PLATFORMTYPE));
    Assert.assertEquals(manufacturer.getName(), object.getString(Platform.MANUFACTURER));
    Assert.assertEquals(uav.getBureau().getName(), object.getString(UAV.BUREAU));
  }

  @Test
  @Request
  public void testSearchFaaNumber()
  {
    List<UAV> results = UAV.search(Area51DataSet.UAV.getFaaNumber(), UAV.FAANUMBER);

    Assert.assertEquals(1, results.size());
    Assert.assertEquals(Area51DataSet.UAV.getServerObject().getOid(), results.get(0).getOid());
  }

  @Test
  @Request
  public void testSearchFaaNumber_Bad()
  {
    List<UAV> results = UAV.search(Area51DataSet.UAV.getFaaNumber() + "BAD", UAV.FAANUMBER);

    Assert.assertEquals(0, results.size());
  }

  @Test
  @Request
  public void testSearchSerialNumber()
  {
    List<UAV> results = UAV.search(Area51DataSet.UAV.getSerialNumber(), UAV.SERIALNUMBER);

    Assert.assertEquals(1, results.size());
    Assert.assertEquals(Area51DataSet.UAV.getServerObject().getOid(), results.get(0).getOid());
  }

  @Test(expected = GenericException.class)
  @Request
  public void testSearchUnknownField()
  {
    UAV.search(Area51DataSet.UAV.getSerialNumber(), "blarg");
  }

  @Test
  @Request
  public void testGetMetadataOptions()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();
    Platform platform = Area51DataSet.PLATFORM.getServerObject();
    PlatformType platformType = platform.getPlatformType();
    Sensor sensor = Area51DataSet.SENSOR.getServerObject();

    JSONObject object = uav.getMetadataOptions();

    Assert.assertNotNull(object);
    Assert.assertEquals(uav.getOid(), object.getString(UAV.OID));
    Assert.assertEquals(uav.getFaaNumber(), object.getString(UAV.FAANUMBER));
    Assert.assertEquals(uav.getSerialNumber(), object.getString(UAV.SERIALNUMBER));
    Assert.assertEquals(platform.getName(), object.getString(UAV.PLATFORM));
    Assert.assertEquals(platformType.getName(), object.getString(Platform.PLATFORMTYPE));
    Assert.assertEquals(uav.getBureau().getDisplayLabel(), object.getString(UAV.BUREAU));

    JSONArray sensors = object.getJSONArray("sensors");

    // Every test sensor is on the test platform
    Assert.assertEquals(2, sensors.length());

    JSONObject sensorObject = null;

    for (int i = 0; i < sensors.length(); i++)
    {
      if (sensors.getJSONObject(i).getString(Sensor.OID).equals(sensor.getOid()))
      {
        sensorObject = sensors.getJSONObject(i);
      }
    }

    Assert.assertNotNull(sensorObject);
    Assert.assertEquals(sensor.getName(), sensorObject.getString(Sensor.NAME));
  }

  @Test
  @Request
  public void testIsPlatformReferenced()
  {
    Assert.assertTrue(UAV.isPlatformReferenced(Area51DataSet.PLATFORM.getServerObject()));
  }

  @Test
  @Request
  public void testGetPlatform()
  {
    Assert.assertEquals(Area51DataSet.PLATFORM.getServerObject().getOid(), Area51DataSet.UAV.getServerObject().getPlatform().getOid());
  }

  @Test
  @Request
  public void testApply()
  {
    JSONObject object = Area51DataSet.UAV.getServerObject().toJSON();
    object.remove(UAV.OID);

    UAV result = UAV.apply(object);

    Assert.assertNotNull(result);

    result.delete();
  }

  @Test(expected = ProblemException.class)
  @Request
  public void testApplyNoPlatform()
  {
    JSONObject object = Area51DataSet.UAV.getServerObject().toJSON();
    object.remove(UAV.OID);
    object.remove(UAV.PLATFORM);

    UAV.apply(object);
  }

  @Test(expected = GenericException.class)
  @Request
  public void testDeletePlatformInUse()
  {
    Area51DataSet.PLATFORM.getServerObject().delete();
  }

  @Test(expected = GenericException.class)
  @Request
  public void testDeleteUAVInUse()
  {
    Area51DataSet.UAV.getServerObject().delete();
  }

  /**
   * Creates a new UAV, separate from the Area51 test data, through
   * {@link UAV#apply(JSONObject)}
   */
  private UAV createUav(String serialNumber, String faaNumber)
  {
    JSONObject object = Area51DataSet.UAV.getServerObject().toJSON();
    object.remove(UAV.OID);
    object.remove(UAV.SEQ);
    object.put(UAV.SERIALNUMBER, serialNumber);
    object.put(UAV.FAANUMBER, faaNumber);
    object.put(UAV.DESCRIPTION, "Description of " + serialNumber);

    return UAV.apply(object);
  }

  @Test
  @Request
  public void testGetAll()
  {
    List<UAV> results = UAV.getAll();

    Assert.assertEquals(1, results.size());
    Assert.assertEquals(Area51DataSet.UAV.getServerObject().getOid(), results.get(0).getOid());
  }

  @Test
  @Request
  public void testGetBureau()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();
    Bureau bureau = Bureau.getByName(Area51DataSet.ORGANIZATION.getCode());

    Assert.assertEquals(bureau.getOid(), uav.getBureauOid());
    Assert.assertEquals(bureau.getOid(), uav.getBureau().getOid());
  }

  @Test
  @Request
  public void testGetServerOrganization()
  {
    ServerOrganization organization = Area51DataSet.UAV.getServerObject().getServerOrganization();

    Assert.assertNotNull(organization);
    Assert.assertEquals(Area51DataSet.ORGANIZATION.getCode(), organization.getCode());
  }

  @Test
  @Request
  public void testToJSONOrganization()
  {
    JSONObject organization = Area51DataSet.UAV.getServerObject().toJSON().getJSONObject(UAV.ORGANIZATION);

    Assert.assertEquals(Area51DataSet.ORGANIZATION.getCode(), organization.getString("code"));
    Assert.assertTrue(organization.has("label"));

    // Properties which are not needed by the UAV are stripped
    Assert.assertFalse(organization.has("contactInfo"));
    Assert.assertFalse(organization.has("enabled"));
    Assert.assertFalse(organization.has("parentCode"));
    Assert.assertFalse(organization.has("parentLabel"));
  }

  @Test
  @Request
  public void testToViewOrganization()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();

    JSONObject object = uav.toView();

    Assert.assertEquals(uav.getServerOrganization().getDisplayLabel().getValue(), object.getString(UAV.ORGANIZATION));
  }

  @Test
  @Request
  public void testGetReferencingMetadata()
  {
    UAV uav = Area51DataSet.UAV.getServerObject();

    List<CollectionMetadata> metadata = uav.getReferencingMetadata();

    Assert.assertFalse(metadata.isEmpty());

    for (CollectionMetadata m : metadata)
    {
      Assert.assertEquals(uav.getOid(), m.getObjectValue(CollectionMetadata.UAV));
    }
  }

  @Test
  @Request
  public void testGetReferencingMetadataNone()
  {
    UAV uav = this.createUav("UT_SERIAL", "UT_FAA");

    try
    {
      Assert.assertTrue(uav.getReferencingMetadata().isEmpty());
    }
    finally
    {
      UAV.get(uav.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyCreate()
  {
    UAV uav = this.createUav("UT_SERIAL", "UT_FAA");

    try
    {
      UAV persisted = UAV.get(uav.getOid());

      Assert.assertEquals("UT_SERIAL", persisted.getSerialNumber());
      Assert.assertEquals("UT_FAA", persisted.getFaaNumber());
      Assert.assertEquals("Description of UT_SERIAL", persisted.getDescription());
      Assert.assertEquals(Area51DataSet.PLATFORM.getServerObject().getOid(), persisted.getPlatform().getOid());
      Assert.assertEquals(Area51DataSet.ORGANIZATION.getCode(), persisted.getServerOrganization().getCode());
      Assert.assertEquals(Long.valueOf(2L), UAV.getCount());
    }
    finally
    {
      UAV.get(uav.getOid()).delete();
    }

    Assert.assertNull(UAV.get(uav.getOid()));
    Assert.assertEquals(Long.valueOf(1L), UAV.getCount());
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    UAV uav = this.createUav("UT_SERIAL", "UT_FAA");

    try
    {
      JSONObject object = UAV.get(uav.getOid()).toJSON();
      object.put(UAV.SERIALNUMBER, "UT_SERIAL2");
      object.put(UAV.FAANUMBER, "UT_FAA2");
      object.remove(UAV.DESCRIPTION);

      UAV updated = UAV.apply(object);

      Assert.assertEquals(uav.getOid(), updated.getOid());

      UAV persisted = UAV.get(uav.getOid());

      Assert.assertEquals("UT_SERIAL2", persisted.getSerialNumber());
      Assert.assertEquals("UT_FAA2", persisted.getFaaNumber());
      Assert.assertNull(persisted.getDescription());

      // Updating does not create a new UAV
      Assert.assertEquals(Long.valueOf(2L), UAV.getCount());
    }
    finally
    {
      UAV.get(uav.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyUpdateWithReferencingMetadata()
  {
    // Updating a UAV used by collection metadata regenerates that metadata
    UAV uav = Area51DataSet.UAV.getServerObject();
    String description = uav.getDescription();

    Assert.assertFalse(uav.getReferencingMetadata().isEmpty());

    JSONObject object = uav.toJSON();
    object.put(UAV.DESCRIPTION, "UPDATED");

    try
    {
      UAV.apply(object);

      Assert.assertEquals("UPDATED", UAV.get(uav.getOid()).getDescription());
    }
    finally
    {
      object.put(UAV.DESCRIPTION, description);

      UAV.apply(object);
    }
  }

  @Test(expected = DataNotFoundException.class)
  @Request
  public void testApplyUnknownOrganization()
  {
    JSONObject object = Area51DataSet.UAV.getServerObject().toJSON();
    object.remove(UAV.OID);
    object.put(UAV.ORGANIZATION, new JSONObject().put("code", "NO_SUCH_ORGANIZATION"));

    UAV.apply(object);
  }

  @Test
  @Request
  public void testSearchNull()
  {
    Assert.assertTrue(UAV.search(null, UAV.FAANUMBER).isEmpty());
  }

  @Test
  @Request
  public void testSearchCaseInsensitive()
  {
    UAV uav = this.createUav("ut_serial", "UT_FAA");

    try
    {
      List<UAV> results = UAV.search("UT_SER", UAV.SERIALNUMBER);

      Assert.assertEquals(1, results.size());
      Assert.assertEquals(uav.getOid(), results.get(0).getOid());
    }
    finally
    {
      UAV.get(uav.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testIsPlatformReferencedFalse()
  {
    UAV uav = this.createUav("UT_SERIAL", "UT_FAA");
    Platform platform = Area51DataSet.PLATFORM.getServerObject();

    try
    {
      // Another platform with the same sensor which no UAV uses
      JSONObject json = platform.toJSON();
      json.remove(Platform.OID);
      json.remove(Platform.SEQ);
      json.put(Platform.NAME, "UT_UNUSED");

      Platform unused = Platform.apply(json);

      try
      {
        Assert.assertFalse(UAV.isPlatformReferenced(unused));
      }
      finally
      {
        Platform.get(unused.getOid()).delete();
      }
    }
    finally
    {
      UAV.get(uav.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testDeleteUnused()
  {
    UAV uav = this.createUav("UT_SERIAL", "UT_FAA");

    UAV.get(uav.getOid()).delete();

    Assert.assertNull(UAV.get(uav.getOid()));
  }

  @Test
  public void testGetMetadataOptionsPointOfContact() throws Exception
  {
    testData.logIn();

    try
    {
      testData.execute(() -> {
        JSONObject object = Area51DataSet.UAV.getServerObject().getMetadataOptions();

        Assert.assertEquals(Area51DataSet.UAV.getServerObject().getServerOrganization().getDisplayLabel().getValue(), object.getString(UAV.ORGANIZATION));

        GeoprismUserQuery query = new GeoprismUserQuery(new QueryFactory());
        query.WHERE(query.getUsername().EQ(TestDataSet.ADMIN_USER_NAME));
        GeoprismUser user = query.getIterator().getAll().get(0);

        JSONObject pointOfContact = object.getJSONObject("pointOfContact");

        Assert.assertEquals(user.getFirstName() + " " + user.getLastName(), pointOfContact.getString("name"));
        Assert.assertEquals(user.getEmail(), pointOfContact.getString("email"));
      });
    }
    finally
    {
      testData.logOut();
    }
  }
}
