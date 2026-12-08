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
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.InstanceTestClassListener;
import gov.geoplatform.uasdm.model.Page;

public class SensorTest extends AbstractSpringTest implements InstanceTestClassListener
{
  private static SensorType type;

  private static Sensor sensor;

  @Request
  public void beforeClassSetup() throws Exception
  {
    WaveLength waveLength = (WaveLength) WaveLength.getPage(new JSONObject()).getResults().get(0);

    type = new SensorType();
    type.setIsMultispectral(false);
    type.setName("TEST");
    type.apply();

    sensor = new Sensor();
    sensor.setName("TEST");
    sensor.setDescription("DESC");
    sensor.setSensorType(type);
    sensor.setRealPixelSizeHeight(new BigDecimal(10));
    sensor.setRealPixelSizeWidth(new BigDecimal(15));
    sensor.setRealSensorHeight(new BigDecimal(1));
    sensor.setRealSensorWidth(new BigDecimal(5));
    sensor.apply();

    sensor.addSensorHasWaveLengthChild(waveLength).apply();
  }

  @Request
  public void afterClassSetup() throws Exception
  {
    if (sensor != null)
    {
      sensor.delete();
    }

    if (type != null)
    {
      type.delete();
    }
  }

  @Test
  @Request
  public void testGetAll()
  {
    List<Sensor> sensors = Sensor.getAll();

    Assert.assertEquals(1, sensors.size());
  }

  @Test
  @Request
  public void testGetCount()
  {
    Assert.assertEquals(Long.valueOf(1L), Sensor.getCount());
  }

  @Test
  @Request
  public void testDefaultGetPage()
  {
    Page<SensorPageView> page = Sensor.getPage(new JSONObject());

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

    Page<SensorPageView> page = Sensor.getPage(criteria);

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
    criteria.put("sortField", Sensor.NAME);
    criteria.put("sortOrder", 0);

    Page<SensorPageView> page = Sensor.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getSensor().getName());
  }

  @Test
  @Request
  public void testGetPageWithMultiSort()
  {
    JSONObject sort1 = new JSONObject();
    sort1.put("field", Sensor.NAME);
    sort1.put("order", 0);

    JSONObject sort2 = new JSONObject();
    sort2.put("field", Sensor.SEQ);
    sort2.put("order", 0);

    JSONArray multiSortMeta = new JSONArray();
    multiSortMeta.put(sort1);
    multiSortMeta.put(sort2);

    JSONObject criteria = new JSONObject();
    criteria.put("multiSortMeta", multiSortMeta);

    Page<SensorPageView> page = Sensor.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getSensor().getName());
  }

  @Test
  @Request
  public void testGetPageWithContainsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "te");
    filter.put("matchMode", "contains");

    JSONObject filters = new JSONObject();
    filters.put(Sensor.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<SensorPageView> page = Sensor.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getSensor().getName());
  }

  @Test
  @Request
  public void testGetPageWithEqualsFilter()
  {
    JSONObject filter = new JSONObject();
    filter.put("value", "TEST");
    filter.put("matchMode", "equals");

    JSONObject filters = new JSONObject();
    filters.put(Sensor.NAME, filter);

    JSONObject criteria = new JSONObject();
    criteria.put("filters", filters);

    Page<SensorPageView> page = Sensor.getPage(criteria);

    Assert.assertNotNull(page);
    Assert.assertEquals(Long.valueOf(1L), page.getCount());
    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
    Assert.assertEquals(1, page.getResults().size());
    Assert.assertEquals("TEST", page.getResults().get(0).getSensor().getName());
  }

  @Test
  @Request
  public void testToJSON()
  {
    JSONObject object = sensor.toJSON();

    Assert.assertNotNull(object);
    Assert.assertEquals(sensor.getOid(), object.getString(Sensor.OID));
    Assert.assertEquals(sensor.getName(), object.getString(Sensor.NAME));
    Assert.assertEquals(sensor.getDescription(), object.getString(Sensor.DESCRIPTION));
    Assert.assertNotNull(object.getString(Sensor.DATECREATED));
    Assert.assertNotNull(object.getString(Sensor.DATEUPDATED));
    Assert.assertEquals(type.getOid(), object.getString(Sensor.SENSOR_TYPE_OID));
    Assert.assertNotNull(object.getJSONObject(Sensor.SENSORTYPE));
    Assert.assertEquals(sensor.getSeq(), Long.valueOf(object.getLong(Sensor.SEQ)));

    JSONArray wavelengths = object.getJSONArray("wavelengths");

    Assert.assertEquals(1, wavelengths.length());

    JSONArray platforms = object.getJSONArray("platforms");

    Assert.assertEquals(0, platforms.length());
  }

  @Test
  @Request
  public void testIsSensorTypeReferenced()
  {
    Assert.assertTrue(Sensor.isSensorTypeReferenced(type));
  }

  @Test
  @Request
  public void testGetSensorType()
  {
    Assert.assertEquals(type.getOid(), sensor.getSensorType().getOid());
  }

  @Test(expected = GenericException.class)
  @Request
  public void testDeleteSensorTypeInUse()
  {
    SensorType.get(type.getOid()).delete();
  }

  @Test
  @Request
  public void testApply()
  {
    JSONObject object = sensor.toJSON();
    object.remove(Sensor.OID);
    object.put(Sensor.NAME, "UPDATE");

    Sensor result = Sensor.apply(object);

    Assert.assertNotNull(result);

    result.delete();
  }

  @Test(expected = GenericException.class)
  @Request
  public void testApplyNoWaveLength()
  {
    JSONObject object = sensor.toJSON();
    object.remove(Sensor.OID);
    object.put("wavelengths", new JSONArray());

    Sensor.apply(object);
  }

  private static WaveLength getWaveLength(String name)
  {
    return WaveLength.getByName(name);
  }

  private static JSONObject createJSON(String name, WaveLength... wavelengths)
  {
    JSONArray array = new JSONArray();

    for (WaveLength w : wavelengths)
    {
      array.put(w.getOid());
    }

    JSONObject json = new JSONObject();
    json.put(Sensor.NAME, name);
    json.put(Sensor.DESCRIPTION, "Description of " + name);
    json.put(Sensor.MODEL, "Model of " + name);
    json.put(Sensor.PIXELSIZEHEIGHT, 10);
    json.put(Sensor.PIXELSIZEWIDTH, 15);
    json.put(Sensor.SENSORHEIGHT, 1);
    json.put(Sensor.SENSORWIDTH, 5);
    json.put(Sensor.FOCALLENGTH, 8.5);
    json.put(Sensor.HASGEOLOGGER, true);
    json.put(Sensor.HIGHRESOLUTION, true);
    json.put(Sensor.COLLECTIONFORMATS, new JSONArray().put(CollectionFormat.LIDAR.name()).put(CollectionFormat.VIDEO_RGB.name()));
    json.put(Sensor.SENSOR_TYPE_OID, type.getOid());
    json.put("wavelengths", array);

    return json;
  }

  private static List<String> getWaveLengthOids(Sensor s)
  {
    return s.getSensorHasWaveLengthChildWaveLengths().stream().map(w -> w.getOid()).sorted().collect(Collectors.toList());
  }

  private static List<String> sorted(String... values)
  {
    return Arrays.stream(values).sorted().collect(Collectors.toList());
  }

  @Test
  @Request
  public void testDefaultCollectionFormats()
  {
    Sensor result = new Sensor();

    Assert.assertEquals(Sensor.DEFAULT_FORMATS, result.getCollectionFormats());
  }

  @Test
  @Request
  public void testSetCollectionFormats()
  {
    Sensor result = new Sensor();
    result.setCollectionFormats(Arrays.asList(CollectionFormat.LIDAR, CollectionFormat.STILL_MULTISPECTRAL));

    Assert.assertEquals(Arrays.asList(CollectionFormat.LIDAR, CollectionFormat.STILL_MULTISPECTRAL), result.getCollectionFormats());
    Assert.assertEquals(new JSONArray().put("LIDAR").put("STILL_MULTISPECTRAL").toString(), result.getSCollectionFormats());
  }

  @Test
  @Request
  public void testSetCollectionFormatsNull()
  {
    Sensor result = new Sensor();
    result.setCollectionFormats(null);

    // A null list is stored as an empty JSON array
    Assert.assertEquals("[]", result.getSCollectionFormats());
    Assert.assertTrue(result.getCollectionFormats().isEmpty());
  }

  @Test
  @Request
  public void testGetCollectionFormatsBlank()
  {
    Sensor result = new Sensor();
    result.setSCollectionFormats("");

    Assert.assertTrue(result.getCollectionFormats().isEmpty());
  }

  @Test(expected = RuntimeException.class)
  @Request
  public void testGetCollectionFormatsInvalid()
  {
    Sensor result = new Sensor();
    result.setSCollectionFormats("[\"NOT_A_FORMAT\"]");

    result.getCollectionFormats();
  }

  @Test
  @Request
  public void testAddCollectionFormat()
  {
    Sensor result = new Sensor();
    result.setCollectionFormats(Arrays.asList(CollectionFormat.VIDEO_RGB));

    result.addCollectionFormat(CollectionFormat.LIDAR);

    Assert.assertEquals(Arrays.asList(CollectionFormat.VIDEO_RGB, CollectionFormat.LIDAR), result.getCollectionFormats());

    // Adding an existing format does not duplicate it
    result.addCollectionFormat(CollectionFormat.VIDEO_RGB);

    Assert.assertEquals(Arrays.asList(CollectionFormat.VIDEO_RGB, CollectionFormat.LIDAR), result.getCollectionFormats());
  }

  @Test(expected = NullPointerException.class)
  @Request
  public void testAddCollectionFormatNull()
  {
    new Sensor().addCollectionFormat(null);
  }

  @Test
  @Request
  public void testGetHasGeologger()
  {
    Sensor result = new Sensor();

    // Null resolves to false
    Assert.assertEquals(Boolean.FALSE, result.getHasGeologger());

    result.setHasGeologger(true);

    Assert.assertEquals(Boolean.TRUE, result.getHasGeologger());
  }

  @Test
  @Request
  public void testToJSONCollectionFormats()
  {
    JSONArray formats = sensor.toJSON().getJSONArray(Sensor.COLLECTIONFORMATS);

    Assert.assertEquals(Sensor.DEFAULT_FORMATS.size(), formats.length());

    for (int i = 0; i < formats.length(); i++)
    {
      Assert.assertEquals(Sensor.DEFAULT_FORMATS.get(i).name(), formats.getString(i));
    }
  }

  @Test
  @Request
  public void testToView()
  {
    Sensor persisted = Sensor.get(sensor.getOid());
    WaveLength waveLength = persisted.getSensorHasWaveLengthChildWaveLengths().get(0);

    JSONObject object = persisted.toView();

    Assert.assertEquals(persisted.getOid(), object.getString(Sensor.OID));
    Assert.assertEquals("TEST", object.getString(Sensor.NAME));
    Assert.assertEquals("DESC", object.getString(Sensor.DESCRIPTION));
    Assert.assertEquals(type.getName(), object.getString(Sensor.SENSORTYPE));
    Assert.assertEquals(10, object.getBigDecimal(Sensor.PIXELSIZEHEIGHT).intValue());
    Assert.assertEquals(15, object.getBigDecimal(Sensor.PIXELSIZEWIDTH).intValue());
    Assert.assertEquals(1, object.getBigDecimal(Sensor.SENSORHEIGHT).intValue());
    Assert.assertEquals(5, object.getBigDecimal(Sensor.SENSORWIDTH).intValue());
    Assert.assertFalse(object.getBoolean(Sensor.HASGEOLOGGER));
    Assert.assertEquals(Sensor.DEFAULT_FORMATS.size(), object.getJSONArray(Sensor.COLLECTIONFORMATS).length());

    JSONArray wavelengths = object.getJSONArray("wavelengths");

    Assert.assertEquals(1, wavelengths.length());
    Assert.assertEquals(waveLength.getOid(), wavelengths.getJSONObject(0).getString(WaveLength.OID));
    Assert.assertEquals(waveLength.getName(), wavelengths.getJSONObject(0).getString(WaveLength.NAME));
  }

  @Test
  @Request
  public void testGetAllJson()
  {
    JSONArray all = Sensor.getAllJson();

    Assert.assertEquals(1, all.length());
    Assert.assertEquals(sensor.getOid(), all.getJSONObject(0).getString(Sensor.OID));
    Assert.assertEquals("TEST", all.getJSONObject(0).getString(Sensor.NAME));
  }

  @Test
  @Request
  public void testGetAllOrderedByName()
  {
    Sensor result = Sensor.apply(createJSON("AAA_FIRST", getWaveLength(WaveLength.NATURAL_COLOR_RGB)));

    try
    {
      List<Sensor> sensors = Sensor.getAll();

      Assert.assertEquals(2, sensors.size());
      Assert.assertEquals("AAA_FIRST", sensors.get(0).getName());
      Assert.assertEquals("TEST", sensors.get(1).getName());
    }
    finally
    {
      Sensor.get(result.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testSearch()
  {
    List<Sensor> results = Sensor.search("es");

    Assert.assertEquals(1, results.size());
    Assert.assertEquals(sensor.getOid(), results.get(0).getOid());

    Assert.assertTrue(Sensor.search("NO_SUCH_SENSOR").isEmpty());
    Assert.assertTrue(Sensor.search(null).isEmpty());
  }

  @Test
  @Request
  public void testIsSensorTypeReferencedFalse()
  {
    SensorType other = new SensorType();
    other.setIsMultispectral(false);
    other.setName("TEST_UNUSED");
    other.apply();

    try
    {
      Assert.assertFalse(Sensor.isSensorTypeReferenced(other));
    }
    finally
    {
      SensorType.get(other.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyCreate()
  {
    WaveLength rgb = getWaveLength(WaveLength.NATURAL_COLOR_RGB);
    WaveLength thermal = getWaveLength(WaveLength.THERMAL);

    Sensor result = Sensor.apply(createJSON("CREATE", rgb, thermal));

    try
    {
      Sensor persisted = Sensor.get(result.getOid());

      Assert.assertEquals("CREATE", persisted.getName());
      Assert.assertEquals("Description of CREATE", persisted.getDescription());
      Assert.assertEquals("Model of CREATE", persisted.getModel());
      Assert.assertEquals(10, persisted.getRealPixelSizeHeight().intValue());
      Assert.assertEquals(15, persisted.getRealPixelSizeWidth().intValue());
      Assert.assertEquals(1, persisted.getRealSensorHeight().intValue());
      Assert.assertEquals(5, persisted.getRealSensorWidth().intValue());
      Assert.assertEquals(0, new BigDecimal("8.5").compareTo(persisted.getRealFocalLength()));
      Assert.assertTrue(persisted.getHasGeologger());
      Assert.assertTrue(persisted.getHighResolution());
      Assert.assertEquals(Arrays.asList(CollectionFormat.LIDAR, CollectionFormat.VIDEO_RGB), persisted.getCollectionFormats());
      Assert.assertEquals(type.getOid(), persisted.getSensorType().getOid());
      Assert.assertNotNull(persisted.getDateCreated());
      Assert.assertNotNull(persisted.getDateUpdated());
      Assert.assertEquals(sorted(rgb.getOid(), thermal.getOid()), getWaveLengthOids(persisted));
    }
    finally
    {
      Sensor.get(result.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyWithoutOptionalFields()
  {
    JSONObject json = createJSON("MINIMAL", getWaveLength(WaveLength.NATURAL_COLOR_RGB));
    json.remove(Sensor.DESCRIPTION);
    json.remove(Sensor.MODEL);
    json.remove(Sensor.FOCALLENGTH);
    json.remove(Sensor.HASGEOLOGGER);
    json.remove(Sensor.HIGHRESOLUTION);
    json.remove(Sensor.COLLECTIONFORMATS);

    Sensor result = Sensor.apply(json);

    try
    {
      Sensor persisted = Sensor.get(result.getOid());

      Assert.assertNull(persisted.getDescription());
      Assert.assertNull(persisted.getModel());
      Assert.assertNull(persisted.getRealFocalLength());
      Assert.assertFalse(persisted.getHasGeologger());

      // Missing collection formats are stored as an empty list, not the
      // defaults
      Assert.assertTrue(persisted.getCollectionFormats().isEmpty());
    }
    finally
    {
      Sensor.get(result.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testApplyUpdate()
  {
    WaveLength rgb = getWaveLength(WaveLength.NATURAL_COLOR_RGB);
    WaveLength thermal = getWaveLength(WaveLength.THERMAL);
    WaveLength nir = getWaveLength(WaveLength.NEAR_INFRARED);

    Sensor created = Sensor.apply(createJSON("BEFORE_UPDATE", rgb, thermal));

    try
    {
      // dateCreated is persisted as a date only, so read back the stored value
      Date dateCreated = Sensor.get(created.getOid()).getDateCreated();

      // Keep thermal, drop RGB and add near infrared
      JSONObject json = createJSON("AFTER_UPDATE", thermal, nir);
      json.put(Sensor.OID, created.getOid());
      json.remove(Sensor.DESCRIPTION);
      json.put(Sensor.HASGEOLOGGER, false);

      Sensor updated = Sensor.apply(json);

      Assert.assertEquals(created.getOid(), updated.getOid());

      Sensor persisted = Sensor.get(created.getOid());

      Assert.assertEquals("AFTER_UPDATE", persisted.getName());
      Assert.assertNull(persisted.getDescription());
      Assert.assertFalse(persisted.getHasGeologger());
      Assert.assertEquals(dateCreated, persisted.getDateCreated());
      Assert.assertEquals(sorted(thermal.getOid(), nir.getOid()), getWaveLengthOids(persisted));
      Assert.assertEquals(Long.valueOf(2L), Sensor.getCount());
    }
    finally
    {
      Sensor.get(created.getOid()).delete();
    }
  }

  @Test(expected = GenericException.class)
  @Request
  public void testApplyUpdateRemovingAllWaveLengths()
  {
    JSONObject json = sensor.toJSON();
    json.put("wavelengths", new JSONArray());

    Sensor.apply(json);
  }

  @Test
  @Request
  public void testGetReferencingMetadataNone()
  {
    Assert.assertTrue(sensor.getReferencingMetadata().isEmpty());
  }

  @Test
  @Request
  public void testGetReferencingMetadata()
  {
    Sensor result = Sensor.apply(createJSON("REFERENCED", getWaveLength(WaveLength.NATURAL_COLOR_RGB)));

    try
    {
      CollectionMetadata metadata = new CollectionMetadata();
      metadata.setSensor(Sensor.get(result.getOid()));
      metadata.apply();

      try
      {
        List<CollectionMetadata> referencing = Sensor.get(result.getOid()).getReferencingMetadata();

        Assert.assertEquals(1, referencing.size());
        Assert.assertEquals(metadata.getOid(), referencing.get(0).getOid());

        // Updating a sensor which is referenced by metadata without a
        // collection or product leaves the metadata in place
        JSONObject json = createJSON("REFERENCED_UPDATED", getWaveLength(WaveLength.NATURAL_COLOR_RGB));
        json.put(Sensor.OID, result.getOid());

        Sensor.apply(json);

        Assert.assertEquals("REFERENCED_UPDATED", Sensor.get(result.getOid()).getName());
        Assert.assertNotNull(CollectionMetadata.get(metadata.getOid()));
      }
      finally
      {
        CollectionMetadata.get(metadata.getOid()).delete();
      }
    }
    finally
    {
      Sensor.get(result.getOid()).delete();
    }
  }

  @Test
  @Request
  public void testDelete()
  {
    Sensor result = Sensor.apply(createJSON("DELETE", getWaveLength(WaveLength.NATURAL_COLOR_RGB)));

    Sensor.get(result.getOid()).delete();

    Assert.assertNull(Sensor.get(result.getOid()));
    Assert.assertEquals(Long.valueOf(1L), Sensor.getCount());
  }
}
