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

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.model.Page;
import org.junit.Assert;

public class PlatformManufacturerTest extends AbstractSpringTest
{

  @Test
  @Request
  public void testGetAll()
  {
    JSONArray manufacturers = PlatformManufacturer.getAll();

    Assert.assertEquals(3, manufacturers.length());
  }

  @Test
  @Request
  public void testGetName()
  {
    PlatformManufacturer result = PlatformManufacturer.getByName("Parrot Anafi USA");

    Assert.assertNotNull(result);
    Assert.assertEquals("Parrot Anafi USA", result.getName());
  }

  @Test
  @Request
  public void testGetBadName()
  {
    PlatformManufacturer result = PlatformManufacturer.getByName("Parrot Anafi USAz");

    Assert.assertNull(result);
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(3L), PlatformManufacturer.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<Classification> page = PlatformManufacturer.getPage(new JSONObject());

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

    Page<Classification> page = PlatformManufacturer.getPage(criteria);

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
    criteria.put("sortField", PlatformManufacturer.NAME);
    criteria.put("sortOrder", 0);

    Page<Classification> page = PlatformManufacturer.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(3L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(3, page.getResults().size());
    Assert.assertEquals("Trimble", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", PlatformManufacturer.NAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", PlatformManufacturer.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<Classification> page = PlatformManufacturer.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(3L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(3, page.getResults().size());
    Assert.assertEquals("Trimble", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "Par");
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(PlatformManufacturer.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = PlatformManufacturer.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("Parrot Anafi USA", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "Parrot Anafi USA");
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(PlatformManufacturer.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<Classification> page = PlatformManufacturer.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("Parrot Anafi USA", page.getResults().get(0).getName());
  }

  @Test
  @Request
  public void testFromJSON()
  {
    String name = "TEST_PLATFORM_MANUFACTURER";
    long seq = 10;

    JSONObject json = new JSONObject();
    json.put(PlatformManufacturer.NAME, name);
    json.put(PlatformManufacturer.SEQ, seq);

    PlatformManufacturer manufacturer = PlatformManufacturer.fromJSON(json);

    Assert.assertEquals(name, manufacturer.getName());
    Assert.assertEquals(Long.valueOf(seq), manufacturer.getSeq());
  }

  private static PlatformManufacturer createManufacturer(String name)
  {
    PlatformManufacturer manufacturer = new PlatformManufacturer();
    manufacturer.setName(name);
    manufacturer.apply();

    return manufacturer;
  }

  @Test
  @Request
  public void testGetByNameConstants()
  {
    for (String name : new String[] { PlatformManufacturer.PARROT_ANAFI_USA, PlatformManufacturer.DJI, PlatformManufacturer.TRIMBLE })
    {
      PlatformManufacturer result = PlatformManufacturer.getByName(name);

      Assert.assertNotNull("Missing manufacturer " + name, result);
      Assert.assertEquals(name, result.getName());
    }
  }

  @Test
  @Request
  public void testApplyCreate()
  {
    PlatformManufacturer manufacturer = createManufacturer("TEST_CREATE");

    try
    {
      Assert.assertEquals(manufacturer.getOid(), PlatformManufacturer.getByName("TEST_CREATE").getOid());
      Assert.assertEquals(Long.valueOf(4L), PlatformManufacturer.getCount());
    }
    finally
    {
      PlatformManufacturer.get(manufacturer.getOid()).delete();
    }

    Assert.assertNull(PlatformManufacturer.getByName("TEST_CREATE"));
    Assert.assertEquals(Long.valueOf(3L), PlatformManufacturer.getCount());
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    PlatformManufacturer manufacturer = createManufacturer("TEST_UPDATE");

    try
    {
      PlatformManufacturer existing = PlatformManufacturer.get(manufacturer.getOid());
      existing.setName("TEST_UPDATED");
      existing.apply();

      PlatformManufacturer persisted = PlatformManufacturer.get(manufacturer.getOid());

      Assert.assertEquals("TEST_UPDATED", persisted.getName());
      Assert.assertNull(PlatformManufacturer.getByName("TEST_UPDATE"));
      Assert.assertEquals(persisted.getOid(), PlatformManufacturer.getByName("TEST_UPDATED").getOid());
      Assert.assertEquals(Long.valueOf(4L), PlatformManufacturer.getCount());
    }
    finally
    {
      PlatformManufacturer.get(manufacturer.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyFromJSON()
  {
    // The round trip used by PlatformManufacturerService.apply
    PlatformManufacturer created = PlatformManufacturer.fromJSON(new JSONObject().put(PlatformManufacturer.NAME, "TEST_FROM_JSON_CREATE"));
    created.apply();

    try
    {
      JSONObject json = PlatformManufacturer.get(created.getOid()).toJSON();
      json.put(PlatformManufacturer.NAME, "TEST_FROM_JSON_UPDATED");

      PlatformManufacturer updated = PlatformManufacturer.fromJSON(json);
      updated.apply();

      Assert.assertEquals(created.getOid(), updated.getOid());
      Assert.assertEquals("TEST_FROM_JSON_UPDATED", PlatformManufacturer.get(created.getOid()).getName());
      Assert.assertEquals(Long.valueOf(4L), PlatformManufacturer.getCount());
    }
    finally
    {
      PlatformManufacturer.get(created.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testToJSON()
  {
    PlatformManufacturer manufacturer = PlatformManufacturer.getByName(PlatformManufacturer.DJI);

    JSONObject object = manufacturer.toJSON();

    Assert.assertEquals(manufacturer.getOid(), object.getString(PlatformManufacturer.OID));
    Assert.assertEquals(PlatformManufacturer.DJI, object.getString(PlatformManufacturer.NAME));

    if (manufacturer.getSeq() != null)
    {
      Assert.assertEquals(manufacturer.getSeq(), Long.valueOf(object.getLong(PlatformManufacturer.SEQ)));
    }
    else
    {
      Assert.assertFalse(object.has(PlatformManufacturer.SEQ));
    }
  }

  @Test
  @Request
  public void testToJSONWithoutSeq()
  {
    PlatformManufacturer manufacturer = new PlatformManufacturer();
    manufacturer.setName("TEST_NO_SEQ");

    JSONObject object = manufacturer.toJSON();

    Assert.assertEquals("TEST_NO_SEQ", object.getString(PlatformManufacturer.NAME));
    Assert.assertFalse(object.has(PlatformManufacturer.SEQ));
  }

  @Test
  @Request
  public void testGetAllContents()
  {
    JSONArray all = PlatformManufacturer.getAll();

    boolean found = false;

    for (int i = 0; i < all.length(); i++)
    {
      JSONObject object = all.getJSONObject(i);

      Assert.assertTrue(object.has(PlatformManufacturer.OID));
      Assert.assertTrue(object.has(PlatformManufacturer.NAME));

      if (object.getString(PlatformManufacturer.NAME).equals(PlatformManufacturer.DJI))
      {
        Assert.assertEquals(PlatformManufacturer.getByName(PlatformManufacturer.DJI).getOid(), object.getString(PlatformManufacturer.OID));

        found = true;
      }
    }

    Assert.assertTrue(found);
  }

  @Test
  @Request
  public void testFromJSONExisting()
  {
    PlatformManufacturer existing = PlatformManufacturer.getByName(PlatformManufacturer.DJI);

    JSONObject json = existing.toJSON();
    json.put(PlatformManufacturer.NAME, "CHANGED");
    json.put(PlatformManufacturer.SEQ, 99L);

    // fromJSON loads the existing manufacturer and updates it without saving
    PlatformManufacturer result = PlatformManufacturer.fromJSON(json);

    Assert.assertFalse(result.isNew());
    Assert.assertEquals(existing.getOid(), result.getOid());
    Assert.assertEquals("CHANGED", result.getName());
    Assert.assertEquals(Long.valueOf(99L), result.getSeq());

    Assert.assertEquals(PlatformManufacturer.DJI, PlatformManufacturer.get(existing.getOid()).getName());
  }

  @Test
  @Request
  public void testFromJSONNewWithoutSeq()
  {
    JSONObject json = new JSONObject();
    json.put(PlatformManufacturer.NAME, "TEST_FROM_JSON");

    PlatformManufacturer result = PlatformManufacturer.fromJSON(json);

    Assert.assertTrue(result.isNew());
    Assert.assertEquals("TEST_FROM_JSON", result.getName());
    Assert.assertNull(result.getSeq());
  }

  @Test
  @Request
  public void testDelete()
  {
    PlatformManufacturer manufacturer = createManufacturer("TEST_DELETE");

    PlatformManufacturer.get(manufacturer.getOid()).delete();

    Assert.assertNull(PlatformManufacturer.get(manufacturer.getOid()));
    Assert.assertNull(PlatformManufacturer.getByName("TEST_DELETE"));
  }

  @Test
  @Request
  public void testDeleteInUse()
  {
    PlatformManufacturer manufacturer = createManufacturer("TEST_IN_USE");
    PlatformType type = new PlatformType();
    type.setName("TEST_PM_IN_USE");
    type.apply();

    try
    {
      Platform platform = new Platform();
      platform.setName("TEST_PM_IN_USE_PLATFORM");
      platform.setPlatformType(type);
      platform.setManufacturer(manufacturer);
      platform.apply();

      try
      {
        PlatformManufacturer.get(manufacturer.getOid()).delete();

        Assert.fail("Expected a GenericException when deleting a manufacturer used by a platform");
      }
      catch (GenericException e)
      {
        // Expected
        Assert.assertNotNull(PlatformManufacturer.get(manufacturer.getOid()));
      }
      finally
      {
        Platform.get(platform.getOid()).delete();
      }
    }
    finally
    {
      PlatformType.get(type.getOid()).delete();

      // Once the platform is gone the manufacturer can be deleted
      PlatformManufacturer.get(manufacturer.getOid()).delete();
    }

    Assert.assertNull(PlatformManufacturer.get(manufacturer.getOid()));
  }
}
