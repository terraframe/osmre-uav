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

public class SensorTypeTest extends AbstractSpringTest
{

  @Test
  @Request
  public void testGetAll()
  {
    JSONArray sensorTypes = SensorType.getAll();

    Assert.assertEquals(3, sensorTypes.length());
  }

  @Test
  @Request
  public void testGetName()
  {
    SensorType result = SensorType.getByName("CMOS");

    Assert.assertNotNull(result);
    Assert.assertEquals("CMOS", result.getName());
  }

  @Test
  @Request
  public void testGetBadName()
  {
    SensorType result = SensorType.getByName("CMOSz");

    Assert.assertNull(result);
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(3L), SensorType.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<Classification> page = SensorType.getPage(new JSONObject());

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(3L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(3, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSizeLimit()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("rows", 2);
    criteria.put("first", 2);

    Page<Classification> page = SensorType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(3L), page.getCount());
    Assert.assertEquals(Integer.valueOf(2), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(2), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSort()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("sortField", SensorType.NAME);
    criteria.put("sortOrder", 0);

    Page<Classification> page = SensorType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(3L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(3, page.getResults().size());
    Assert.assertEquals("Multispectral", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", SensorType.NAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", SensorType.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<Classification> page = SensorType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(3L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(3, page.getResults().size());
    Assert.assertEquals("Multispectral", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "cm");
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(SensorType.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = SensorType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("CMOS", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "CMOS");
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(SensorType.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = SensorType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("CMOS", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testFromJSON()
  {
    String name = "TEST_SENSOR_TYPE";
    long seq = 10;

    JSONObject json = new JSONObject();
    json.put(SensorType.NAME, name);
    json.put(SensorType.SEQ, seq);

    SensorType sensorType = SensorType.fromJSON(json);

    Assert.assertEquals(name, sensorType.getName());
    Assert.assertEquals(Long.valueOf(seq), sensorType.getSeq());
  }

  private static SensorType createSensorType(String name)
  {
    SensorType type = new SensorType();
    type.setName(name);
    type.apply();

    return type;
  }

  private static Sensor createSensor(String name, SensorType type)
  {
    Sensor sensor = new Sensor();
    sensor.setName(name);
    sensor.setSensorType(type);
    sensor.setRealPixelSizeHeight(new BigDecimal(10));
    sensor.setRealPixelSizeWidth(new BigDecimal(15));
    sensor.setRealSensorHeight(new BigDecimal(1));
    sensor.setRealSensorWidth(new BigDecimal(5));
    sensor.apply();

    return sensor;
  }

  @Test
  @Request
  public void testApplyNewDefaults()
  {
    SensorType type = new SensorType();
    type.setName("TEST_DEFAULTS");
    type.setIsMultispectral(true);
    type.setIsLidar(true);
    type.apply();

    try
    {
      // New sensor types always start out as neither multispectral nor lidar
      SensorType persisted = SensorType.get(type.getOid());

      Assert.assertEquals(Boolean.FALSE, persisted.getIsMultispectral());
      Assert.assertEquals(Boolean.FALSE, persisted.getIsLidar());
      Assert.assertFalse(persisted.isLidar());
      Assert.assertEquals(Long.valueOf(4L), SensorType.getCount());
    }
    finally
    {
      SensorType.get(type.getOid()).delete();
    }

    Assert.assertEquals(Long.valueOf(3L), SensorType.getCount());
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    SensorType type = createSensorType("TEST_UPDATE");

    try
    {
      SensorType existing = SensorType.get(type.getOid());
      existing.setName("TEST_UPDATED");
      existing.setIsMultispectral(true);
      existing.setIsLidar(true);
      existing.apply();

      // Flags can be set on an existing sensor type
      SensorType persisted = SensorType.get(type.getOid());

      Assert.assertEquals("TEST_UPDATED", persisted.getName());
      Assert.assertEquals(Boolean.TRUE, persisted.getIsMultispectral());
      Assert.assertTrue(persisted.isLidar());
      Assert.assertEquals(persisted.getOid(), SensorType.getByName("TEST_UPDATED").getOid());
    }
    finally
    {
      SensorType.get(type.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testIsLidar()
  {
    SensorType type = new SensorType();

    // Null resolves to false
    Assert.assertNull(type.getIsLidar());
    Assert.assertFalse(type.isLidar());

    type.setIsLidar(false);

    Assert.assertFalse(type.isLidar());

    type.setIsLidar(true);

    Assert.assertTrue(type.isLidar());
  }

  @Test
  @Request
  public void testToJSON()
  {
    SensorType type = SensorType.getByName(SensorType.CMOS);

    JSONObject object = type.toJSON();

    Assert.assertEquals(type.getOid(), object.getString(SensorType.OID));
    Assert.assertEquals(SensorType.CMOS, object.getString(SensorType.NAME));

    if (type.getSeq() != null)
    {
      Assert.assertEquals(type.getSeq(), Long.valueOf(object.getLong(SensorType.SEQ)));
    }
    else
    {
      Assert.assertFalse(object.has(SensorType.SEQ));
    }
  }

  @Test
  @Request
  public void testToJSONWithoutSeq()
  {
    SensorType type = new SensorType();
    type.setName("TEST_NO_SEQ");

    JSONObject object = type.toJSON();

    Assert.assertEquals("TEST_NO_SEQ", object.getString(SensorType.NAME));
    Assert.assertFalse(object.has(SensorType.SEQ));
  }

  @Test
  @Request
  public void testGetAllContents()
  {
    JSONArray all = SensorType.getAll();

    boolean found = false;

    for (int i = 0; i < all.length(); i++)
    {
      JSONObject object = all.getJSONObject(i);

      Assert.assertTrue(object.has(SensorType.OID));

      if (object.getString(SensorType.NAME).equals(SensorType.CMOS))
      {
        Assert.assertEquals(SensorType.getByName(SensorType.CMOS).getOid(), object.getString(SensorType.OID));

        found = true;
      }
    }

    Assert.assertTrue(found);
  }

  @Test
  @Request
  public void testFromJSONExisting()
  {
    SensorType existing = SensorType.getByName(SensorType.CMOS);

    JSONObject json = existing.toJSON();
    json.put(SensorType.NAME, "CHANGED");
    json.put(SensorType.SEQ, 99L);

    // fromJSON loads the existing sensor type and updates it without saving
    SensorType result = SensorType.fromJSON(json);

    Assert.assertFalse(result.isNew());
    Assert.assertEquals(existing.getOid(), result.getOid());
    Assert.assertEquals("CHANGED", result.getName());
    Assert.assertEquals(Long.valueOf(99L), result.getSeq());

    Assert.assertEquals(SensorType.CMOS, SensorType.get(existing.getOid()).getName());
  }

  @Test
  @Request
  public void testFromJSONNew()
  {
    JSONObject json = new JSONObject();
    json.put(SensorType.NAME, "TEST_FROM_JSON");

    SensorType result = SensorType.fromJSON(json);

    Assert.assertTrue(result.isNew());
    Assert.assertEquals("TEST_FROM_JSON", result.getName());
    Assert.assertNull(result.getSeq());
  }

  @Test
  @Request
  public void testDelete()
  {
    SensorType type = createSensorType("TEST_DELETE");

    SensorType.get(type.getOid()).delete();

    Assert.assertNull(SensorType.get(type.getOid()));
    Assert.assertNull(SensorType.getByName("TEST_DELETE"));
  }

  @Test
  @Request
  public void testDeleteInUse()
  {
    SensorType type = createSensorType("TEST_IN_USE");

    try
    {
      Sensor sensor = createSensor("TEST_IN_USE_SENSOR", type);

      try
      {
        SensorType.get(type.getOid()).delete();

        Assert.fail("Expected a GenericException when deleting a sensor type used by a sensor");
      }
      catch (GenericException e)
      {
        // Expected
      }
      finally
      {
        Sensor.get(sensor.getOid()).delete();
      }
    }
    finally
    {
      // Once the sensor is gone the sensor type can be deleted
      SensorType.get(type.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testGetReferencingMetadataNone()
  {
    SensorType type = createSensorType("TEST_NO_METADATA");

    try
    {
      Assert.assertTrue(SensorType.get(type.getOid()).getReferencingMetadata().isEmpty());
    }
    finally
    {
      SensorType.get(type.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testGetReferencingMetadata()
  {
    SensorType type = createSensorType("TEST_METADATA");

    try
    {
      Sensor sensor = createSensor("TEST_METADATA_SENSOR", type);

      try
      {
        CollectionMetadata metadata = new CollectionMetadata();
        metadata.setSensor(Sensor.get(sensor.getOid()));
        metadata.apply();

        try
        {
          List<CollectionMetadata> referencing = SensorType.get(type.getOid()).getReferencingMetadata();

          Assert.assertEquals(1, referencing.size());
          Assert.assertEquals(metadata.getOid(), referencing.get(0).getOid());

          // Updating a sensor type which is referenced by metadata without a
          // collection or product leaves the metadata in place
          SensorType existing = SensorType.get(type.getOid());
          existing.setName("TEST_METADATA_UPDATED");
          existing.apply();

          Assert.assertEquals("TEST_METADATA_UPDATED", SensorType.get(type.getOid()).getName());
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
}
