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
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.model.Page;
import org.junit.Assert;

public class WaveLengthTest extends AbstractSpringTest
{

  @Test
  @Request
  public void testGetAll()
  {
    JSONArray waveLengths = WaveLength.getAll();

    Assert.assertEquals(5, waveLengths.length());
  }

  @Test
  @Request
  public void testGetName()
  {
    WaveLength result = WaveLength.getByName("LiDAR");

    Assert.assertNotNull(result);
    Assert.assertEquals("LiDAR", result.getName());
  }

  @Test
  @Request
  public void testGetBadName()
  {
    WaveLength result = WaveLength.getByName("LiDARz");

    Assert.assertNull(result);
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(5L), WaveLength.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<Classification> page = WaveLength.getPage(new JSONObject());

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(5L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(5, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSizeLimit()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("rows", 2);
    criteria.put("first", 2);

    Page<Classification> page = WaveLength.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(5L), page.getCount());
    Assert.assertEquals(Integer.valueOf(2), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(2), page.getPageSize());
    Assert.assertEquals(2, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSort()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("sortField", WaveLength.NAME);
    criteria.put("sortOrder", 0);

    Page<Classification> page = WaveLength.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(5L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(5, page.getResults().size());
    Assert.assertEquals("Thermal", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", WaveLength.NAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", WaveLength.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<Classification> page = WaveLength.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(5L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(5, page.getResults().size());
    Assert.assertEquals("Thermal", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "Li");
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(WaveLength.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = WaveLength.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("LiDAR", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "LiDAR");
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(WaveLength.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = WaveLength.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("LiDAR", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testFromJSON()
  {
    String name = "TEST_WAVELENGTH";
    long seq = 10;

    JSONObject json = new JSONObject();
    json.put(WaveLength.NAME, name);
    json.put(WaveLength.SEQ, seq);

    WaveLength waveLength = WaveLength.fromJSON(json);

    Assert.assertEquals(name, waveLength.getName());
    Assert.assertEquals(Long.valueOf(seq), waveLength.getSeq());
  }

  private static WaveLength createWaveLength(String name)
  {
    WaveLength waveLength = new WaveLength();
    waveLength.setName(name);
    waveLength.apply();

    return waveLength;
  }

  private static SensorType createSensorType(String name)
  {
    SensorType type = new SensorType();
    type.setName(name);
    type.apply();

    return type;
  }

  private static Sensor createSensor(String name, SensorType type, WaveLength waveLength)
  {
    Sensor sensor = new Sensor();
    sensor.setName(name);
    sensor.setSensorType(type);
    sensor.setRealPixelSizeHeight(new BigDecimal(10));
    sensor.setRealPixelSizeWidth(new BigDecimal(15));
    sensor.setRealSensorHeight(new BigDecimal(1));
    sensor.setRealSensorWidth(new BigDecimal(5));
    sensor.apply();

    sensor.addSensorHasWaveLengthChild(waveLength).apply();

    return sensor;
  }

  @Test
  @Request
  public void testGetByNameConstants()
  {
    for (String name : new String[] { WaveLength.LiDAR, WaveLength.NATURAL_COLOR_RGB, WaveLength.NEAR_INFRARED, WaveLength.RED_EDGE, WaveLength.THERMAL })
    {
      WaveLength result = WaveLength.getByName(name);

      Assert.assertNotNull("Missing wavelength " + name, result);
      Assert.assertEquals(name, result.getName());
    }
  }

  @Test
  @Request
  public void testApplyCreate()
  {
    WaveLength waveLength = createWaveLength("TEST_CREATE");

    try
    {
      Assert.assertEquals(waveLength.getOid(), WaveLength.getByName("TEST_CREATE").getOid());
      Assert.assertEquals(Long.valueOf(6L), WaveLength.getCount());
    }
    finally
    {
      WaveLength.get(waveLength.getOid()).delete();
    }

    Assert.assertNull(WaveLength.getByName("TEST_CREATE"));
    Assert.assertEquals(Long.valueOf(5L), WaveLength.getCount());
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    WaveLength waveLength = createWaveLength("TEST_UPDATE");

    try
    {
      WaveLength existing = WaveLength.get(waveLength.getOid());
      existing.setName("TEST_UPDATED");
      existing.apply();

      WaveLength persisted = WaveLength.get(waveLength.getOid());

      Assert.assertEquals("TEST_UPDATED", persisted.getName());
      Assert.assertNull(WaveLength.getByName("TEST_UPDATE"));
      Assert.assertEquals(persisted.getOid(), WaveLength.getByName("TEST_UPDATED").getOid());
      Assert.assertEquals(Long.valueOf(6L), WaveLength.getCount());
    }
    finally
    {
      WaveLength.get(waveLength.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testToJSON()
  {
    WaveLength waveLength = WaveLength.getByName(WaveLength.THERMAL);

    JSONObject object = waveLength.toJSON();

    Assert.assertEquals(waveLength.getOid(), object.getString(WaveLength.OID));
    Assert.assertEquals(WaveLength.THERMAL, object.getString(WaveLength.NAME));

    if (waveLength.getSeq() != null)
    {
      Assert.assertEquals(waveLength.getSeq(), Long.valueOf(object.getLong(WaveLength.SEQ)));
    }
    else
    {
      Assert.assertFalse(object.has(WaveLength.SEQ));
    }
  }

  @Test
  @Request
  public void testToJSONWithoutSeq()
  {
    WaveLength waveLength = new WaveLength();
    waveLength.setName("TEST_NO_SEQ");

    JSONObject object = waveLength.toJSON();

    Assert.assertEquals("TEST_NO_SEQ", object.getString(WaveLength.NAME));
    Assert.assertFalse(object.has(WaveLength.SEQ));
  }

  @Test
  @Request
  public void testGetAllContents()
  {
    JSONArray all = WaveLength.getAll();

    boolean found = false;

    for (int i = 0; i < all.length(); i++)
    {
      JSONObject object = all.getJSONObject(i);

      Assert.assertTrue(object.has(WaveLength.OID));
      Assert.assertTrue(object.has(WaveLength.NAME));

      if (object.getString(WaveLength.NAME).equals(WaveLength.THERMAL))
      {
        Assert.assertEquals(WaveLength.getByName(WaveLength.THERMAL).getOid(), object.getString(WaveLength.OID));

        found = true;
      }
    }

    Assert.assertTrue(found);
  }

  @Test
  @Request
  public void testFromJSONExisting()
  {
    WaveLength existing = WaveLength.getByName(WaveLength.THERMAL);

    JSONObject json = existing.toJSON();
    json.put(WaveLength.NAME, "CHANGED");
    json.put(WaveLength.SEQ, 99L);

    // fromJSON loads the existing wavelength and updates it without saving
    WaveLength result = WaveLength.fromJSON(json);

    Assert.assertFalse(result.isNew());
    Assert.assertEquals(existing.getOid(), result.getOid());
    Assert.assertEquals("CHANGED", result.getName());
    Assert.assertEquals(Long.valueOf(99L), result.getSeq());

    Assert.assertEquals(WaveLength.THERMAL, WaveLength.get(existing.getOid()).getName());
  }

  @Test
  @Request
  public void testFromJSONNewWithoutSeq()
  {
    JSONObject json = new JSONObject();
    json.put(WaveLength.NAME, "TEST_FROM_JSON");

    WaveLength result = WaveLength.fromJSON(json);

    Assert.assertTrue(result.isNew());
    Assert.assertEquals("TEST_FROM_JSON", result.getName());
    Assert.assertNull(result.getSeq());
  }

  @Test
  @Request
  public void testGetReferencingMetadataNone()
  {
    WaveLength waveLength = createWaveLength("TEST_NO_METADATA");

    try
    {
      Assert.assertTrue(WaveLength.get(waveLength.getOid()).getReferencingMetadata().isEmpty());
    }
    finally
    {
      WaveLength.get(waveLength.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testGetReferencingMetadata()
  {
    WaveLength waveLength = createWaveLength("TEST_METADATA");

    try
    {
      SensorType type = createSensorType("TEST_WL_METADATA");

      try
      {
        Sensor sensor = createSensor("TEST_WL_METADATA_SENSOR", type, waveLength);

        try
        {
          CollectionMetadata metadata = new CollectionMetadata();
          metadata.setSensor(Sensor.get(sensor.getOid()));
          metadata.apply();

          try
          {
            List<CollectionMetadata> referencing = WaveLength.get(waveLength.getOid()).getReferencingMetadata();

            Assert.assertEquals(1, referencing.size());
            Assert.assertEquals(metadata.getOid(), referencing.get(0).getOid());

            // Updating a wavelength which is referenced by metadata without a
            // collection or product leaves the metadata in place
            WaveLength existing = WaveLength.get(waveLength.getOid());
            existing.setName("TEST_METADATA_UPDATED");
            existing.apply();

            Assert.assertEquals("TEST_METADATA_UPDATED", WaveLength.get(waveLength.getOid()).getName());
            Assert.assertNotNull(CollectionMetadata.get(metadata.getOid()));
          }
          finally
          {
            CollectionMetadata.get(metadata.getOid()).delete();
          }
        }
        finally
        {
          Sensor.get(sensor.getOid()).delete();
        }
      }
      finally
      {
        SensorType.get(type.getOid()).delete();
      }
    }
    finally
    {
      WaveLength.get(waveLength.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testIsReferenced()
  {
    WaveLength waveLength = createWaveLength("TEST_REFERENCED");
    SensorType type = createSensorType("TEST_WL_REFERENCED");

    try
    {
      Assert.assertFalse(WaveLength.get(waveLength.getOid()).isReferenced());

      Sensor sensor = createSensor("TEST_WL_REFERENCED_SENSOR", type, waveLength);

      try
      {
        Assert.assertTrue(WaveLength.get(waveLength.getOid()).isReferenced());
      }
      finally
      {
        Sensor.get(sensor.getOid()).delete();
      }

      Assert.assertFalse(WaveLength.get(waveLength.getOid()).isReferenced());
    }
    finally
    {
      SensorType.get(type.getOid()).delete();
      WaveLength.get(waveLength.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testDeleteUsedBySensor()
  {
    WaveLength waveLength = createWaveLength("TEST_IN_USE");
    SensorType type = createSensorType("TEST_WL_IN_USE");

    try
    {
      Sensor sensor = createSensor("TEST_WL_IN_USE_SENSOR", type, waveLength);

      try
      {
        WaveLength.get(waveLength.getOid()).delete();

        Assert.fail("Expected a GenericException when deleting a wavelength used by a sensor");
      }
      catch (GenericException e)
      {
        // Expected: the wavelength and the sensor's edge to it are untouched
        Assert.assertNotNull(WaveLength.get(waveLength.getOid()));
        Assert.assertEquals(1, Sensor.get(sensor.getOid()).getSensorHasWaveLengthChildWaveLengths().size());
      }
      finally
      {
        Sensor.get(sensor.getOid()).delete();
      }
    }
    finally
    {
      SensorType.get(type.getOid()).delete();

      // Once the sensor is gone the wavelength can be deleted
      WaveLength.get(waveLength.getOid()).delete();
    }

    Assert.assertNull(WaveLength.get(waveLength.getOid()));
  }
}
