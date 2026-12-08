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

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.InstanceTestClassListener;
import gov.geoplatform.uasdm.model.Page;
import org.junit.Assert;

public class PlatformTest extends AbstractSpringTest implements InstanceTestClassListener
{
  private static PlatformManufacturer manufacturer;

  private static PlatformType         platformType;

  private static Platform             platform;

  private static SensorType           sensorType;

  private static Sensor               sensor;

  @Override
  @Request
  public void beforeClassSetup() throws Exception
  {
    WaveLength waveLength = (WaveLength) WaveLength.getPage(new JSONObject()).getResults().get(0);

    sensorType = new SensorType();
    sensorType.setIsMultispectral(false);
    sensorType.setName("TEST");
    sensorType.apply();

    sensor = new Sensor();
    sensor.setName("TEST");
    sensor.setDescription("DESC");
    sensor.setSensorType(sensorType);
    sensor.setRealPixelSizeHeight(new BigDecimal(10));
    sensor.setRealPixelSizeWidth(new BigDecimal(15));
    sensor.setRealSensorHeight(new BigDecimal(1));
    sensor.setRealSensorWidth(new BigDecimal(5));
    sensor.apply();

    sensor.addSensorHasWaveLengthChild(waveLength).apply();

    manufacturer = new PlatformManufacturer();
    manufacturer.setName("TEST");
    manufacturer.apply();

    platformType = new PlatformType();
    platformType.setName("TEST");
    platformType.apply();

    platform = new Platform();
    platform.setName("TEST");
    platform.setDescription("DESC");
    platform.setManufacturer(manufacturer);
    platform.setPlatformType(platformType);
    platform.apply();

    platform.addPlatformHasSensorChild(sensor).apply();
  }
  
  @Override
  @Request
  public void afterClassSetup() throws Exception
  {
    if (platform != null)
    {
      platform.delete();
    }

    if (platformType != null)
    {
      platformType.delete();
    }

    if (manufacturer != null)
    {
      manufacturer.delete();
    }

    if (sensor != null)
    {
      sensor.delete();
    }

    if (sensorType != null)
    {
      sensorType.delete();
    }
  }

  @Test
  @Request
  public void testGetAll()
  {
    JSONArray platforms = Platform.getAll();

    Assert.assertEquals(1, platforms.length());
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(1L), Platform.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<Platform> page = Platform.getPage(new JSONObject());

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

    Page<Platform> page = Platform.getPage(criteria);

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
    criteria.put("sortField", Platform.NAME);
    criteria.put("sortOrder", 0);

    Page<Platform> page = Platform.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", Platform.NAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", Platform.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<Platform> page = Platform.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "te");
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(Platform.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Platform> page = Platform.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "TEST");
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(Platform.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Platform> page = Platform.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testToJSON()
  {
    JSONObject object = platform.toJSON();

    Assert.assertNotNull(object);
    Assert.assertEquals(platform.getOid(), object.getString(Platform.OID));
    Assert.assertEquals(platform.getName(), object.getString(Platform.NAME));
    Assert.assertEquals(platform.getDescription(), object.getString(Platform.DESCRIPTION));
    Assert.assertNotNull(object.getString(Platform.DATECREATED));
    Assert.assertNotNull(object.getString(Platform.DATEUPDATED));
    Assert.assertEquals(platformType.getOid(), object.getString(Platform.PLATFORM_TYPE_OID));
    Assert.assertNotNull(object.getJSONObject(Platform.PLATFORMTYPE));
    Assert.assertEquals(manufacturer.getOid(), object.getString(Platform.MANUFACTURER));
    Assert.assertEquals(platform.getSeq(), Long.valueOf(object.getLong(Platform.SEQ)));

    // List<Sensor> sensors = this.getPlatformHasSensorChildSensors();
    //
    // JSONArray array = sensors.stream().map(w ->
    // w.getOid()).collect(Collector.of(JSONArray::new, JSONArray::put,
    // JSONArray::put));
    //
    // object.put("sensors", array);
    //
    // return object;

  }

  @Test
  @Request
  public void testIsPlatformManufacturerReferenced()
  {
    Assert.assertTrue(Platform.isPlatformManufacturerReferenced(manufacturer));
  }

  @Test
  @Request
  public void testIsPlatformTypeReferenced()
  {
    Assert.assertTrue(Platform.isPlatformTypeReferenced(platformType));
  }

  @Test
  @Request
  public void testGetPlatformManufacturer()
  {
    Assert.assertEquals(manufacturer.getOid(), platform.getManufacturer().getOid());
  }

  @Test
  @Request
  public void testGetPlatformType()
  {
    Assert.assertEquals(platformType.getOid(), platform.getPlatformType().getOid());
  }

  @Test
  @Request
  public void testApply()
  {
    JSONObject object = platform.toJSON();
    object.remove(Platform.OID);
    object.put(Platform.NAME, "UPDATE");

    Platform result = Platform.apply(object);

    Assert.assertNotNull(result);

    result.delete();
  }

  @Test(expected = GenericException.class)
  @Request
  public void testApplyNoSesnor()
  {
    JSONObject object = platform.toJSON();
    object.remove(Platform.OID);
    object.put("sensors", new JSONArray());

    Platform.apply(object);
  }

  @Test(expected = GenericException.class)
  @Request
  public void testDeletePlatformTypeInUse()
  {
    PlatformType.get(platformType.getOid()).delete();
  }

  @Test(expected = GenericException.class)
  @Request
  public void testDeletePlatformManufacturerInUse()
  {
    PlatformManufacturer.get(manufacturer.getOid()).delete();
  }

  @Test
  @Request
  public void testSensorReference()
  {
    JSONObject object = sensor.toJSON();
    JSONArray platforms = object.getJSONArray("platforms");

    Assert.assertEquals(1, platforms.length());

    JSONObject result = platforms.getJSONObject(0);

    Assert.assertEquals(platform.getName(), result.getString(Platform.NAME));
  }

  private static Sensor createSensor(String name)
  {
    Sensor result = new Sensor();
    result.setName(name);
    result.setDescription("DESC");
    result.setSensorType(sensorType);
    result.setRealPixelSizeHeight(new BigDecimal(10));
    result.setRealPixelSizeWidth(new BigDecimal(15));
    result.setRealSensorHeight(new BigDecimal(1));
    result.setRealSensorWidth(new BigDecimal(5));
    result.apply();

    return result;
  }

  private static JSONObject createJSON(String name, Sensor... sensors)
  {
    JSONArray array = new JSONArray();

    for (Sensor s : sensors)
    {
      array.put(s.getOid());
    }

    JSONObject json = new JSONObject();
    json.put(Platform.NAME, name);
    json.put(Platform.DESCRIPTION, "Description of " + name);
    json.put(Platform.PLATFORM_TYPE_OID, platformType.getOid());
    json.put(Platform.MANUFACTURER, manufacturer.getOid());
    json.put("sensors", array);

    return json;
  }

  private static List<String> getSensorOids(Platform p)
  {
    return p.getPlatformHasSensorChildSensors().stream().map(s -> s.getOid()).sorted().collect(Collectors.toList());
  }

  @Test
  @Request
  public void testApplyCreate()
  {
    Platform result = Platform.apply(createJSON("CREATE", sensor));

    try
    {
      Platform persisted = Platform.get(result.getOid());

      Assert.assertNotNull(persisted);
      Assert.assertEquals("CREATE", persisted.getName());
      Assert.assertEquals("Description of CREATE", persisted.getDescription());
      Assert.assertEquals(platformType.getOid(), persisted.getPlatformType().getOid());
      Assert.assertEquals(manufacturer.getOid(), persisted.getManufacturer().getOid());
      Assert.assertNotNull(persisted.getDateCreated());
      Assert.assertNotNull(persisted.getDateUpdated());
      Assert.assertEquals(List.of(sensor.getOid()), getSensorOids(persisted));
    }
    finally
    {
      Platform.get(result.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    Sensor other = createSensor("TEST_OTHER");

    try
    {
      Platform created = Platform.apply(createJSON("BEFORE_UPDATE", sensor));

      try
      {
        // dateCreated is persisted as a date only, so read back the stored value
        Date dateCreated = Platform.get(created.getOid()).getDateCreated();

        // Update the existing platform: rename it, clear the description and
        // swap the assigned sensor
        JSONObject json = createJSON("AFTER_UPDATE", other);
        json.put(Platform.OID, created.getOid());
        json.remove(Platform.DESCRIPTION);

        Platform updated = Platform.apply(json);

        Assert.assertEquals(created.getOid(), updated.getOid());

        Platform persisted = Platform.get(created.getOid());

        Assert.assertEquals("AFTER_UPDATE", persisted.getName());
        Assert.assertNull(persisted.getDescription());
        Assert.assertEquals(platformType.getOid(), persisted.getPlatformType().getOid());
        Assert.assertEquals(manufacturer.getOid(), persisted.getManufacturer().getOid());
        Assert.assertEquals(List.of(other.getOid()), getSensorOids(persisted));
        Assert.assertEquals(dateCreated, persisted.getDateCreated());
      }
      finally
      {
        Platform.get(created.getOid()).delete();
      }
    }
    finally
    {
      Sensor.get(other.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyUpdateKeepsExistingSensors()
  {
    Sensor other = createSensor("TEST_OTHER");

    try
    {
      Platform created = Platform.apply(createJSON("KEEP_SENSORS", sensor));

      try
      {
        JSONObject json = createJSON("KEEP_SENSORS", sensor, other);
        json.put(Platform.OID, created.getOid());

        Platform.apply(json);

        List<String> expected = List.of(sensor.getOid(), other.getOid()).stream().sorted().collect(Collectors.toList());

        Assert.assertEquals(expected, getSensorOids(Platform.get(created.getOid())));
      }
      finally
      {
        Platform.get(created.getOid()).delete();
      }
    }
    finally
    {
      Sensor.get(other.getOid()).delete();
    }
  }

  @Test(expected = GenericException.class)
  @Request
  public void testApplyUpdateRemovingAllSensors()
  {
    JSONObject json = platform.toJSON();
    json.put("sensors", new JSONArray());

    Platform.apply(json);
  }

  @Test
  @Request
  public void testToJSONSensors()
  {
    JSONArray sensors = platform.toJSON().getJSONArray("sensors");

    Assert.assertEquals(1, sensors.length());
    Assert.assertEquals(sensor.getOid(), sensors.getString(0));
  }

  @Test
  @Request
  public void testSearch()
  {
    List<Platform> results = Platform.search("es");

    Assert.assertEquals(1, results.size());
    Assert.assertEquals(platform.getOid(), results.get(0).getOid());

    Assert.assertTrue(Platform.search("NO_SUCH_PLATFORM").isEmpty());
    Assert.assertTrue(Platform.search(null).isEmpty());
  }

  @Test
  @Request
  public void testGetAllPlatformsOrderedByName()
  {
    Platform result = Platform.apply(createJSON("AAA_FIRST", sensor));

    try
    {
      List<Platform> platforms = Platform.getAllPlatforms();

      Assert.assertEquals(2, platforms.size());
      Assert.assertEquals("AAA_FIRST", platforms.get(0).getName());
      Assert.assertEquals("TEST", platforms.get(1).getName());

      JSONArray all = Platform.getAll();

      Assert.assertEquals(2, all.length());
      Assert.assertEquals(result.getOid(), all.getJSONObject(0).getString(Platform.OID));
      Assert.assertEquals("AAA_FIRST", all.getJSONObject(0).getString(Platform.NAME));
    }
    finally
    {
      Platform.get(result.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testGetReferencingMetadataNone()
  {
    Assert.assertTrue(platform.getReferencingMetadata().isEmpty());
  }

  @Test
  @Request
  public void testIsReferencedAfterDelete()
  {
    PlatformType otherType = new PlatformType();
    otherType.setName("TEST_OTHER_TYPE");
    otherType.apply();

    try
    {
      JSONObject json = createJSON("REFERENCE", sensor);
      json.put(Platform.PLATFORM_TYPE_OID, otherType.getOid());

      Platform result = Platform.apply(json);

      Assert.assertTrue(Platform.isPlatformTypeReferenced(otherType));

      Platform.get(result.getOid()).delete();

      Assert.assertFalse(Platform.isPlatformTypeReferenced(otherType));
    }
    finally
    {
      PlatformType.get(otherType.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testDeleteInUseByUav()
  {
    Platform result = Platform.apply(createJSON("IN_USE", sensor));

    try
    {
      UAV uav = new UAV();
      uav.setPlatform(result);
      uav.setSerialNumber("PT_SERIAL");
      uav.setFaaNumber("PT_FAA");
      uav.apply();

      try
      {
        Platform.get(result.getOid()).delete();

        Assert.fail("Expected a GenericException when deleting a platform used by a UAV");
      }
      catch (GenericException e)
      {
        // Expected
      }
      finally
      {
        UAV.get(uav.getOid()).delete();
      }
    }
    finally
    {
      // Once the UAV is gone the platform can be deleted
      Platform.get(result.getOid()).delete();
    }

    Assert.assertNull(Platform.get(result.getOid()));
  }
}
