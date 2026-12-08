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

public class PlatformTypeTest extends AbstractSpringTest
{

  @Test
  @Request
  public void testGetAll()
  {
    JSONArray platformTypes = PlatformType.getAll();

    Assert.assertEquals(6, platformTypes.length());
  }

  @Test
  @Request
  public void testGetName()
  {
    PlatformType result = PlatformType.getByName("Helicopter");

    Assert.assertNotNull(result);
    Assert.assertEquals("Helicopter", result.getName());
  }

  @Test
  @Request
  public void testGetBadName()
  {
    PlatformType result = PlatformType.getByName("Helicopterz");

    Assert.assertNull(result);
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(6L), PlatformType.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<Classification> page = PlatformType.getPage(new JSONObject());

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(6L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(6, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSizeLimit()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("rows", 2);
    criteria.put("first", 2);

    Page<Classification> page = PlatformType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(6L), page.getCount());
    Assert.assertEquals(Integer.valueOf(2), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(2), page.getPageSize());
    Assert.assertEquals(2, page.getResults().size());
  }

  @Test
  @Request
  public void testGetPageWithSort()
  {
    JSONObject criteria = new JSONObject();
    criteria.put("sortField", PlatformType.NAME);
    criteria.put("sortOrder", 0);

    Page<Classification> page = PlatformType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(6L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(6, page.getResults().size());
    Assert.assertEquals("VTOL Fixed-wing", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", PlatformType.NAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", PlatformType.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<Classification> page = PlatformType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(6L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(6, page.getResults().size());
    Assert.assertEquals("VTOL Fixed-wing", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "Li");
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(PlatformType.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = PlatformType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("Helicopter", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "Helicopter");
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(PlatformType.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = PlatformType.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("Helicopter", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testFromJSON()
  {
    String name = "TEST_PLATFORM_TYPE";
    long seq = 10;

    JSONObject json = new JSONObject();
    json.put(PlatformType.NAME, name);
    json.put(PlatformType.SEQ, seq);

    PlatformType platformType = PlatformType.fromJSON(json);

    Assert.assertEquals(name, platformType.getName());
    Assert.assertEquals(Long.valueOf(seq), platformType.getSeq());
  }

  private static PlatformType createPlatformType(String name)
  {
    PlatformType type = new PlatformType();
    type.setName(name);
    type.apply();

    return type;
  }

  private static PlatformManufacturer createManufacturer(String name)
  {
    PlatformManufacturer manufacturer = new PlatformManufacturer();
    manufacturer.setName(name);
    manufacturer.apply();

    return manufacturer;
  }

  private static Platform createPlatform(String name, PlatformType type, PlatformManufacturer manufacturer)
  {
    Platform platform = new Platform();
    platform.setName(name);
    platform.setPlatformType(type);
    platform.setManufacturer(manufacturer);
    platform.apply();

    return platform;
  }

  @Test
  @Request
  public void testGetByNameFixedWing()
  {
    PlatformType result = PlatformType.getByName(PlatformType.FIXED_WING);

    Assert.assertNotNull(result);
    Assert.assertEquals(PlatformType.FIXED_WING, result.getName());
  }

  @Test
  @Request
  public void testApplyCreate()
  {
    PlatformType type = createPlatformType("TEST_CREATE");

    try
    {
      Assert.assertEquals(type.getOid(), PlatformType.getByName("TEST_CREATE").getOid());
      Assert.assertEquals(Long.valueOf(7L), PlatformType.getCount());
    }
    finally
    {
      PlatformType.get(type.getOid()).delete();
    }

    Assert.assertNull(PlatformType.getByName("TEST_CREATE"));
    Assert.assertEquals(Long.valueOf(6L), PlatformType.getCount());
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    PlatformType type = createPlatformType("TEST_UPDATE");

    try
    {
      PlatformType existing = PlatformType.get(type.getOid());
      existing.setName("TEST_UPDATED");
      existing.apply();

      PlatformType persisted = PlatformType.get(type.getOid());

      Assert.assertEquals("TEST_UPDATED", persisted.getName());
      Assert.assertNull(PlatformType.getByName("TEST_UPDATE"));
      Assert.assertEquals(persisted.getOid(), PlatformType.getByName("TEST_UPDATED").getOid());
      Assert.assertEquals(Long.valueOf(7L), PlatformType.getCount());
    }
    finally
    {
      PlatformType.get(type.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testToJSON()
  {
    PlatformType type = PlatformType.getByName(PlatformType.FIXED_WING);

    JSONObject object = type.toJSON();

    Assert.assertEquals(type.getOid(), object.getString(PlatformType.OID));
    Assert.assertEquals(PlatformType.FIXED_WING, object.getString(PlatformType.NAME));

    if (type.getSeq() != null)
    {
      Assert.assertEquals(type.getSeq(), Long.valueOf(object.getLong(PlatformType.SEQ)));
    }
    else
    {
      Assert.assertFalse(object.has(PlatformType.SEQ));
    }
  }

  @Test
  @Request
  public void testToJSONWithoutSeq()
  {
    PlatformType type = new PlatformType();
    type.setName("TEST_NO_SEQ");

    JSONObject object = type.toJSON();

    Assert.assertEquals("TEST_NO_SEQ", object.getString(PlatformType.NAME));
    Assert.assertFalse(object.has(PlatformType.SEQ));
  }

  @Test
  @Request
  public void testGetAllContents()
  {
    JSONArray all = PlatformType.getAll();

    boolean found = false;

    for (int i = 0; i < all.length(); i++)
    {
      JSONObject object = all.getJSONObject(i);

      Assert.assertTrue(object.has(PlatformType.OID));
      Assert.assertTrue(object.has(PlatformType.NAME));

      if (object.getString(PlatformType.NAME).equals(PlatformType.FIXED_WING))
      {
        Assert.assertEquals(PlatformType.getByName(PlatformType.FIXED_WING).getOid(), object.getString(PlatformType.OID));

        found = true;
      }
    }

    Assert.assertTrue(found);
  }

  @Test
  @Request
  public void testFromJSONExisting()
  {
    PlatformType existing = PlatformType.getByName(PlatformType.FIXED_WING);

    JSONObject json = existing.toJSON();
    json.put(PlatformType.NAME, "CHANGED");
    json.put(PlatformType.SEQ, 99L);

    // fromJSON loads the existing platform type and updates it without saving
    PlatformType result = PlatformType.fromJSON(json);

    Assert.assertFalse(result.isNew());
    Assert.assertEquals(existing.getOid(), result.getOid());
    Assert.assertEquals("CHANGED", result.getName());
    Assert.assertEquals(Long.valueOf(99L), result.getSeq());

    Assert.assertEquals(PlatformType.FIXED_WING, PlatformType.get(existing.getOid()).getName());
  }

  @Test
  @Request
  public void testFromJSONNewWithoutSeq()
  {
    JSONObject json = new JSONObject();
    json.put(PlatformType.NAME, "TEST_FROM_JSON");

    PlatformType result = PlatformType.fromJSON(json);

    Assert.assertTrue(result.isNew());
    Assert.assertEquals("TEST_FROM_JSON", result.getName());
    Assert.assertNull(result.getSeq());
  }

  @Test
  @Request
  public void testDelete()
  {
    PlatformType type = createPlatformType("TEST_DELETE");

    PlatformType.get(type.getOid()).delete();

    Assert.assertNull(PlatformType.get(type.getOid()));
    Assert.assertNull(PlatformType.getByName("TEST_DELETE"));
  }

  @Test
  @Request
  public void testDeleteInUse()
  {
    PlatformType type = createPlatformType("TEST_IN_USE");
    PlatformManufacturer manufacturer = createManufacturer("TEST_PT_IN_USE");

    try
    {
      Platform platform = createPlatform("TEST_PT_IN_USE_PLATFORM", type, manufacturer);

      try
      {
        PlatformType.get(type.getOid()).delete();

        Assert.fail("Expected a GenericException when deleting a platform type used by a platform");
      }
      catch (GenericException e)
      {
        // Expected
        Assert.assertNotNull(PlatformType.get(type.getOid()));
      }
      finally
      {
        Platform.get(platform.getOid()).delete();
      }
    }
    finally
    {
      PlatformManufacturer.get(manufacturer.getOid()).delete();

      // Once the platform is gone the platform type can be deleted
      PlatformType.get(type.getOid()).delete();
    }

    Assert.assertNull(PlatformType.get(type.getOid()));
  }

  @Test
  @Request
  public void testGetReferencingMetadataNone()
  {
    PlatformType type = createPlatformType("TEST_NO_METADATA");

    try
    {
      Assert.assertTrue(PlatformType.get(type.getOid()).getReferencingMetadata().isEmpty());
    }
    finally
    {
      PlatformType.get(type.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testGetReferencingMetadata()
  {
    PlatformType type = createPlatformType("TEST_METADATA");
    PlatformManufacturer manufacturer = createManufacturer("TEST_PT_METADATA");
    SensorType sensorType = new SensorType();
    sensorType.setName("TEST_PT_METADATA");
    sensorType.apply();

    try
    {
      Sensor sensor = new Sensor();
      sensor.setName("TEST_PT_METADATA_SENSOR");
      sensor.setSensorType(sensorType);
      sensor.setRealPixelSizeHeight(new BigDecimal(10));
      sensor.setRealPixelSizeWidth(new BigDecimal(15));
      sensor.setRealSensorHeight(new BigDecimal(1));
      sensor.setRealSensorWidth(new BigDecimal(5));
      sensor.apply();

      try
      {
        Platform platform = createPlatform("TEST_PT_METADATA_PLATFORM", type, manufacturer);
        platform.addPlatformHasSensorChild(sensor).apply();

        try
        {
          CollectionMetadata metadata = new CollectionMetadata();
          metadata.setSensor(Sensor.get(sensor.getOid()));
          metadata.apply();

          try
          {
            // Metadata is found through platform type -> platform -> sensor
            List<CollectionMetadata> referencing = PlatformType.get(type.getOid()).getReferencingMetadata();

            Assert.assertEquals(1, referencing.size());
            Assert.assertEquals(metadata.getOid(), referencing.get(0).getOid());

            // Updating a platform type which is referenced by metadata without
            // a collection or product leaves the metadata in place
            PlatformType existing = PlatformType.get(type.getOid());
            existing.setName("TEST_METADATA_UPDATED");
            existing.apply();

            Assert.assertEquals("TEST_METADATA_UPDATED", PlatformType.get(type.getOid()).getName());
            Assert.assertNotNull(CollectionMetadata.get(metadata.getOid()));
          }
          finally
          {
            CollectionMetadata.get(metadata.getOid()).delete();
          }
        }
        finally
        {
          Platform.get(platform.getOid()).delete();
        }
      }
      finally
      {
        Sensor.get(sensor.getOid()).delete();
      }
    }
    finally
    {
      SensorType.get(sensorType.getOid()).delete();
      PlatformManufacturer.get(manufacturer.getOid()).delete();
      PlatformType.get(type.getOid()).delete();
    }
  }
}
