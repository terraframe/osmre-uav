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
import java.io.StringWriter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONWriter;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.locationtech.jts.geom.Point;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.runwaysdk.dataaccess.ProgrammingErrorException;
import com.runwaysdk.session.Request;
import com.runwaysdk.session.RequestType;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.DuplicateComponentException;
import gov.geoplatform.uasdm.bus.InvalidUasComponentNameException;
import gov.geoplatform.uasdm.bus.UasComponentDeleteException;
import gov.geoplatform.uasdm.processing.geolocation.ValidationErrorType;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.test.TestUserInfo;
import gov.geoplatform.uasdm.view.Artifact;
import gov.geoplatform.uasdm.view.AssignImageSetView;
import gov.geoplatform.uasdm.view.AttributeType;
import gov.geoplatform.uasdm.model.CollectionIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.ProductIF;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.view.ComponentProductDTO;
import gov.geoplatform.uasdm.view.SiteObject;
import gov.geoplatform.uasdm.view.SiteObjectsResultSet;

public class UasComponentTest extends Area51DataTest
{
  private Site                 site;

  private Project              project;

  private Mission              mission;

  private Collection           collection;

  private Document             target;

  private Document             source;

  private Document             image;

  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    site = (Site) Area51DataSet.SITE_AREA_51.getServerObject();
    project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();
    mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    target = Area51DataSet.ORTHO_DOCUMENT.getServerObject();
    image = Area51DataSet.IMAGE_DOCUMENT.getServerObject();
    source = Area51DataSet.RAW_DOCUMENT.getServerObject();

    testData.logIn();
  }

  @After
  @Request
  public void tearDown()
  {
    testData.logOut();

    testData.tearDownInstanceData();
  }

  @Test
  @Request
  public void testGenerateFolderName()
  {
    String folderName = collection.generateFolderName(mission);

    Assert.assertEquals("fishbed_e", folderName);
  }

  @Test
  @Request
  public void testGetArtifacts()
  {
    JSONArray artifacts = collection.getArtifacts();
    
    JSONObject artifact = artifacts.getJSONObject(0);

    Assert.assertTrue(artifact.has(ImageryComponent.DEM));
    Assert.assertTrue(artifact.has(ImageryComponent.ORTHO));
    Assert.assertTrue(artifact.has(ImageryComponent.PTCLOUD));

    Assert.assertEquals(0, artifact.getJSONObject(ImageryComponent.DEM).getJSONArray("items").length());
    Assert.assertEquals(0, artifact.getJSONObject(ImageryComponent.PTCLOUD).getJSONArray("items").length());

    JSONArray orthoItems = artifact.getJSONObject(ImageryComponent.ORTHO).getJSONArray("items");
    Assert.assertEquals(1, orthoItems.length());

    JSONObject ortho = orthoItems.getJSONObject(0);

    Assert.assertEquals(target.getOid(), ortho.getString("id"));
  }

  @Test
  @Request
  public void testRemoveArtifacts()
  {
    collection.removeArtifacts(testData.PRODUCT.getServerObject(), ImageryComponent.ORTHO, true);

    Assert.assertNull(Document.get(target.getOid()));
    Assert.assertNull(Document.get(image.getOid()));
  }

  @Test
  @Request
  public void testGetSiteObjects_Raw()
  {
    SiteObjectsResultSet results = collection.getSiteObjects(ImageryComponent.RAW, 1L, 20L);

    Assert.assertEquals(ImageryComponent.RAW, results.getFolder());
    Assert.assertEquals(Long.valueOf(1L), results.getPageNumber());
    Assert.assertEquals(Long.valueOf(20L), results.getPageSize());
    Assert.assertEquals(Long.valueOf(1L), results.getTotalObjects());

    List<SiteObject> objects = results.getObjects();

    Assert.assertEquals(1, objects.size());

    SiteObject object = objects.get(0);

    Assert.assertEquals(object.getKey(), source.getS3location());
  }

  @Test
  @Request
  public void testGetSiteObjects_Collection()
  {
    SiteObjectsResultSet results = collection.getSiteObjects(null, 1L, 20L);

    Assert.assertNull(results.getFolder());
    Assert.assertEquals(Long.valueOf(1L), results.getPageNumber());
    Assert.assertEquals(Long.valueOf(20L), results.getPageSize());
    Assert.assertEquals(Long.valueOf(5L), results.getTotalObjects());

    List<SiteObject> objects = results.getObjects();

    Assert.assertEquals(5, objects.size());

    SiteObject object = objects.get(0);

    Assert.assertEquals(object.getKey(), collection.buildRawKey());
  }

  @Test(expected = ProgrammingErrorException.class)
  @Request
  public void testGetSiteObjects_Ortho()
  {
    collection.getSiteObjects(ImageryComponent.ORTHO, 1L, 20L);
  }

  @Test
  @Request
  public void testGetProperties()
  {
    JSONObject properties = collection.getProperties();

    Assert.assertEquals(collection.getName(), properties.getString("name"));
    Assert.assertEquals(collection.getOid(), properties.getString("oid"));
  }

  @Test
  @Request
  public void testWriteFeature() throws IOException
  {
    StringWriter writer = new StringWriter();

    collection.writeFeature(new JSONWriter(writer));

    String result = writer.toString();

    Assert.assertNotNull(result);
  }

  @Test
  @Request
  public void testFeature() throws IOException
  {
    Point geoPoint = site.getGeoPoint();

    Assert.assertNotNull(geoPoint);

    // Create the bounds condition
    JSONObject sw = new JSONObject();
    sw.put("lng", "0");
    sw.put("lat", "0");

    JSONObject ne = new JSONObject();
    ne.put("lng", "170");
    ne.put("lat", "80");

    JSONObject bbox = new JSONObject();
    bbox.put("_sw", sw);
    bbox.put("_ne", ne);

    JSONObject bounds = new JSONObject();
    bounds.put("field", "bounds");
    bounds.put("value", bbox);

    // Create the bureau condition
    JSONObject bureau = new JSONObject();
    bureau.put("field", "bureau");
    bureau.put("value", site.getBureauOid());

    // Create the bureau condition
    JSONObject name = new JSONObject();
    name.put("field", "name");
    name.put("value", site.getName());

    JSONArray array = new JSONArray();
    array.put(bounds);
    array.put(bureau);
    array.put(name);

    JSONObject conditions = new JSONObject();
    conditions.put("array", array);

    JSONObject results = UasComponent.features(conditions.toString());

    Assert.assertNotNull(results);

    JSONArray features = results.getJSONArray("features");

    Assert.assertEquals(1, features.length());

    JSONObject feature = features.getJSONObject(0);

    Assert.assertTrue(feature.has("geometry"));
    Assert.assertEquals("Feature", feature.getString("type"));
    Assert.assertEquals(site.getOid(), feature.getString("id"));

    JSONObject properties = feature.getJSONObject("properties");
    Assert.assertEquals(site.getName(), properties.getString("name"));
    Assert.assertEquals(site.getOid(), properties.getString("oid"));
  }

  @Test
  @Request
  public void testBbox() throws IOException
  {
    JSONArray result = UasComponent.bbox();

    Assert.assertNotNull(result);
  }

  @Test
  @Request
  public void testGetDerivedProducts_Mission() throws IOException
  {
    List<ComponentProductDTO> results = mission.getDerivedProducts(null, null);

    Assert.assertEquals(1, results.size());

    ComponentProductDTO result = results.get(0);

    Assert.assertEquals(testData.PRODUCT.getServerObject().getOid(), result.getPrimary().getOid());
  }

  @Test
  @Request
  public void testGetDerivedProducts_Project() throws IOException
  {
    List<ComponentProductDTO> results = project.getDerivedProducts(null, null);

    Assert.assertEquals(1, results.size());

    ComponentProductDTO result = results.get(0);

    Assert.assertEquals(testData.PRODUCT.getServerObject().getOid(), result.getPrimary().getOid());
  }

  @Test
  @Request
  public void testGetDerivedProducts_Site() throws IOException
  {
    List<ComponentProductDTO> results = site.getDerivedProducts(null, null);

    Assert.assertEquals(1, results.size());

    ComponentProductDTO result = results.get(0);

    Assert.assertEquals(testData.PRODUCT.getServerObject().getOid(), result.getPrimary().getOid());
  }

  @Test
  @Request
  public void testGetChild() throws IOException
  {
    UasComponentIF child = site.getChild(project.getName());

    Assert.assertEquals(project.getOid(), child.getOid());
  }

  @Test
  @Request
  public void testIsDuplicateFolderName_Root() throws IOException
  {
    Assert.assertFalse(site.isDuplicateFolderName(null, site.getFolderName()));
  }

  @Test
  @Request
  public void testIsDuplicateFolderName_Child() throws IOException
  {
    Assert.assertFalse(project.isDuplicateFolderName(site, project.getFolderName()));
  }

  @Test
  @Request
  public void testGetExcludes() throws IOException
  {
    Assert.assertEquals(0, collection.getExcludes().size());

    image.setExclude(true);
    image.apply();

    Assert.assertEquals(1, collection.getExcludes().size());
  }

  @Test
  @Request
  public void testToMetadataMessage() throws IOException
  {
    JSONArray messages = Collection.toMetadataMessage(Arrays.asList(collection));

    Assert.assertEquals(1, messages.length());

    JSONObject message = messages.getJSONObject(0);

    Assert.assertEquals("Metadata missing for collection [Fishbed_E]", message.getString("message"));
    Assert.assertEquals(collection.getOid(), message.getString("collectionId"));
    Assert.assertEquals(collection.getName(), message.getString("collectionName"));
    Assert.assertEquals(3, message.getJSONArray("ancestors").length());
  }

  @Test
  public void testGetMissingMetadata()
  {
    getMissingMetadata(testData.clientRequest.getSessionId());
  }

  @Request(RequestType.SESSION)
  public void getMissingMetadata(String sessionId)
  {
    Assert.assertEquals(0, Collection.getMissingMetadata(1, 10).size());
    Assert.assertEquals(0, Collection.getMissingMetadataCount());
  }

  /*
   * Creating children
   */

  @Test
  @Request
  public void testCreateChild()
  {
    // Site and Project override createChild, a mission uses the default child
    Assert.assertTrue(mission.createChild(Collection.CLASS) instanceof Collection);
  }

  @Test
  @Request
  public void testApplyWithParent()
  {
    Mission child = newMission("New Mission!");

    try
    {
      child.applyWithParent(project);

      // The folder name is made safe and the S3 location is under the parent
      Assert.assertEquals("newmission", child.getFolderName());
      Assert.assertEquals(project.getS3location() + "newmission/", child.getS3location());

      Mockito.verify(this.remoteFileService).createFolder(project.getS3location() + "newmission/");

      // The child is linked to its parent
      Assert.assertEquals(child.getOid(), project.getChild("New Mission!").getOid());
      Assert.assertEquals(project.getOid(), child.getParents().get(0).getOid());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  @Request
  public void testApplyWithParentInvalidFolderName()
  {
    Mission child = newMission("Invalid");
    child.setFolderName("invalid folder");

    try
    {
      child.applyWithParent(project);

      Assert.fail("A component with an invalid folder name was created");
    }
    catch (InvalidUasComponentNameException e)
    {
      // Expected
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  @Request
  public void testApplyWithParentDuplicateFolderName()
  {
    Mission child = newMission("Duplicate");
    child.setFolderName(mission.getFolderName());

    try
    {
      child.applyWithParent(project);

      Assert.fail("A component with a duplicate folder name was created");
    }
    catch (DuplicateComponentException e)
    {
      Assert.assertEquals(mission.getFolderName(), e.getChildName());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  public void testApplySetsOwner()
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Mission child = newMission("Owned Mission");

      try
      {
        child.applyWithParent(Area51DataSet.PROJECT_DREAMLAND.getServerObject());

        Assert.assertEquals(Area51DataSet.USER_STANDARD.getServerObject().getOid(), child.getOwnerOid());
      }
      finally
      {
        // The owner may delete their own component
        deleteIfApplied(child);
      }
    });
  }

  @Test
  @Request
  public void testGenerateFolderNameWhenTaken()
  {
    Mission taken = newMission("Taken");

    try
    {
      taken.applyWithParent(project);

      Assert.assertEquals("taken", taken.getFolderName());

      // The folder name is taken by the existing mission, so a count is added
      Assert.assertEquals("taken0", newMission("Taken").generateFolderName(project));
    }
    finally
    {
      deleteIfApplied(taken);
    }
  }

  @Test
  @Request
  public void testAddComponent()
  {
    Mission child = newMission("Unlinked");

    try
    {
      child.setFolderName("unlinked");
      child.setS3location(project.getS3location() + "unlinked/");
      child.apply();

      Assert.assertEquals(0, child.getParents().size());

      child.addComponent(project);

      Assert.assertEquals(project.getOid(), child.getParents().get(0).getOid());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  /*
   * Warnings
   */

  @Test
  @Request
  public void testWarnings()
  {
    Assert.assertTrue(collection.getWarningsAsList().isEmpty());

    collection.setWarningsFromList(Arrays.asList(ValidationErrorType.INVALID_SRS, ValidationErrorType.MISSING_VALUES));

    Assert.assertEquals(Arrays.asList(ValidationErrorType.INVALID_SRS, ValidationErrorType.MISSING_VALUES), collection.getWarningsAsList());
  }

  @Test
  @Request
  public void testSetEmptyWarnings()
  {
    collection.setWarningsFromList(Arrays.asList(ValidationErrorType.INVALID_SRS));
    collection.setWarningsFromList(new java.util.LinkedList<ValidationErrorType>());

    Assert.assertNull(collection.getWarnings());

    collection.setWarningsFromList(null);

    Assert.assertNull(collection.getWarnings());
  }

  @Test
  @Request
  public void testUnknownWarningIsIgnored()
  {
    collection.setWarnings(new JSONArray(Arrays.asList("NOT_A_WARNING", ValidationErrorType.INVALID_SRS.name())).toString());

    Assert.assertEquals(Arrays.asList(ValidationErrorType.INVALID_SRS), collection.getWarningsAsList());
  }

  /*
   * S3 keys and files
   */

  @Test
  @Request
  public void testBuildS3Key()
  {
    Assert.assertEquals(project.getS3location() + mission.getFolderName() + "/", mission.buildS3Key(project));
    Assert.assertEquals(site.getFolderName() + "/", site.buildS3Key(null));
  }

  @Test
  @Request
  public void testBuildFolderKeys()
  {
    String location = collection.getS3location();

    Assert.assertEquals(location + ImageryComponent.RAW + "/", collection.buildRawKey());
    Assert.assertEquals(location + ImageryComponent.VIDEO + "/", collection.buildVideoKey());
    Assert.assertEquals(location + ImageryComponent.PTCLOUD + "/", collection.buildPointCloudKey());
    Assert.assertEquals(location + ImageryComponent.DEM + "/", collection.buildDemKey());
    Assert.assertEquals(location + ImageryComponent.ORTHO + "/", collection.buildOrthoKey());
  }

  @Test
  @Request
  public void testCreateAndDeleteS3Folder()
  {
    mission.createS3Folder("test/folder/");

    Mockito.verify(this.remoteFileService).createFolder("test/folder/");

    mission.deleteS3Folder("test/folder/", null);

    Mockito.verify(this.remoteFileService).deleteObjects(ArgumentMatchers.eq("test/folder/"), ArgumentMatchers.any());
  }

  @Test
  @Request
  public void testDeleteObject()
  {
    String key = source.getS3location();

    collection.deleteObject(key);

    Assert.assertNull(Document.find(key));
  }

  @Test
  @Request
  public void testDownloadReport()
  {
    ProductIF product = Area51DataSet.PRODUCT.getServerObject();

    collection.downloadReport(product.getProductName(), ImageryComponent.ORTHO);

    Mockito.verify(this.remoteFileService).download(collection.getS3location(product, ImageryComponent.ORTHO) + "report.pdf");
  }

  @Test(expected = GenericException.class)
  @Request
  public void testDownloadReportUnknownProduct()
  {
    collection.downloadReport("not_a_product", ImageryComponent.ORTHO);
  }

  @Test
  @Request
  public void testGetArtifactObjects()
  {
    Artifact[] artifacts = collection.getArtifactObjects(Area51DataSet.PRODUCT.getServerObject());

    Assert.assertEquals(3, artifacts.length);
    Assert.assertEquals(ImageryComponent.DEM, artifacts[0].getFolder());
    Assert.assertEquals(ImageryComponent.ORTHO, artifacts[1].getFolder());
    Assert.assertEquals(ImageryComponent.PTCLOUD, artifacts[2].getFolder());

    // Only the ortho tif is an artifact
    Assert.assertEquals(0, artifacts[0].getObjects().size());
    Assert.assertEquals(1, artifacts[1].getObjects().size());
    Assert.assertEquals(target.getOid(), artifacts[1].getObjects().get(0).getId());
    Assert.assertEquals(0, artifacts[2].getObjects().size());
  }

  @Test
  @Request
  public void testRegenerateMetadata()
  {
    // Writes the metadata of each product below the mission to S3
    mission.regenerateMetadata();

    Mockito.verify(this.remoteFileService, Mockito.atLeastOnce()).uploadFile(ArgumentMatchers.any(), ArgumentMatchers.anyString(), ArgumentMatchers.any());
  }

  /*
   * Hierarchy
   */

  @Test
  @Request
  public void testGetParents()
  {
    List<UasComponentIF> parents = collection.getParents();

    Assert.assertEquals(1, parents.size());
    Assert.assertEquals(mission.getOid(), parents.get(0).getOid());

    Assert.assertEquals(0, site.getParents().size());
  }

  @Test
  @Request
  public void testGetAncestors()
  {
    List<UasComponentIF> ancestors = collection.getAncestors();

    // From the closest parent up
    Assert.assertEquals(3, ancestors.size());
    Assert.assertEquals(mission.getOid(), ancestors.get(0).getOid());
    Assert.assertEquals(project.getOid(), ancestors.get(1).getOid());
    Assert.assertEquals(site.getOid(), ancestors.get(2).getOid());
  }

  @Test
  @Request
  public void testGetChildren()
  {
    Assert.assertEquals(project.getOid(), site.getChildren().get(0).getOid());
    Assert.assertEquals(mission.getOid(), project.getChildren().get(0).getOid());
    Assert.assertEquals(collection.getOid(), mission.getChildren().get(0).getOid());

    Assert.assertEquals(Long.valueOf(1L), mission.getNumberOfChildren());
  }

  @Test
  @Request
  public void testGetChildrenWithConditions()
  {
    JSONObject condition = new JSONObject();
    condition.put("field", Collection.COLLECTIONDATE);
    condition.put("value", gov.geoplatform.uasdm.Util.formatIso8601(collection.getCollectionDate(), false));

    JSONObject conditions = new JSONObject();
    conditions.put("array", new JSONArray(Arrays.asList(condition)));

    List<UasComponentIF> children = site.getChildrenWithConditions(conditions.toString());

    Assert.assertEquals(1, children.size());
    Assert.assertEquals(project.getOid(), children.get(0).getOid());
  }

  @Test
  @Request
  public void testGetDerivedCollections()
  {
    // Every collection below the component
    for (UasComponent component : new UasComponent[] { site, project, mission })
    {
      List<CollectionIF> collections = component.getDerivedCollections();

      Assert.assertEquals(1, collections.size());
      Assert.assertEquals(collection.getOid(), collections.get(0).getOid());
    }
  }

  @Test
  @Request
  public void testGetUasComponent()
  {
    Assert.assertSame(mission, mission.getUasComponent());
  }

  @Test
  @Request
  public void testAttributes()
  {
    // Collection does not add attributes of its own
    List<AttributeType> attributes = collection.attributes();

    Assert.assertEquals(5, attributes.size());
    Assert.assertEquals(UasComponent.NAME, attributes.get(0).getName());
    Assert.assertEquals(UasComponent.FOLDERNAME, attributes.get(1).getName());
    Assert.assertEquals(UasComponent.DESCRIPTION, attributes.get(2).getName());
    Assert.assertEquals(UasComponent.HASPIICONCERN, attributes.get(3).getName());
    Assert.assertEquals(UasComponent.ISPRIVATE, attributes.get(4).getName());
  }

  @Test
  @Request
  public void testNeedsUpdate()
  {
    Assert.assertFalse(mission.needsUpdate());

    mission.setDescription("Updated description");

    Assert.assertTrue(mission.needsUpdate());
  }

  /*
   * Products
   */

  @Test
  @Request
  public void testGetPrimaryProduct()
  {
    Optional<ProductIF> primary = collection.getPrimaryProduct();

    Assert.assertTrue(primary.isPresent());
    Assert.assertEquals(Area51DataSet.PRODUCT.getServerObject().getOid(), primary.get().getOid());

    Assert.assertFalse(mission.getPrimaryProduct().isPresent());
  }

  @Test
  @Request
  public void testSetPrimaryProduct()
  {
    ProductIF second = collection.createProductIfNotExist("second_product");

    collection.setPrimaryProduct(second);

    Assert.assertEquals(second.getOid(), collection.getPrimaryProduct().get().getOid());
    Assert.assertFalse(Area51DataSet.PRODUCT.getServerObject().isPrimary());
  }

  @Test
  @Request
  public void testGetPrimaryProductCleansMultiplePrimaries()
  {
    Product second = (Product) collection.createProductIfNotExist("second_product");
    second.setPrimary(true);
    second.apply();

    // Only one primary product is kept
    Assert.assertTrue(collection.getPrimaryProduct().isPresent());

    long primaries = collection.getProducts().stream().filter(p -> p.isPrimary()).count();

    Assert.assertEquals(1, primaries);
  }

  @Test
  @Request
  public void testGetProductWithBlankName()
  {
    Assert.assertFalse(collection.getProduct(null).isPresent());
    Assert.assertFalse(collection.getProduct("").isPresent());
    Assert.assertFalse(collection.getProduct("not_a_product").isPresent());
  }

  @Test
  @Request
  public void testRemoveProduct()
  {
    collection.createProductIfNotExist("second_product");

    collection.removeProduct("second_product");

    Assert.assertFalse(collection.getProduct("second_product").isPresent());

    // Removing a product which does not exist does nothing
    collection.removeProduct("not_a_product");
  }

  @Test
  @Request
  public void testRemovePrimaryProduct()
  {
    try
    {
      collection.removeProduct(Area51DataSet.PRODUCT.getProductName());

      Assert.fail("The primary product was removed");
    }
    catch (GenericException e)
    {
      // Expected
    }

    Assert.assertTrue(collection.getProduct(Area51DataSet.PRODUCT.getProductName()).isPresent());
  }

  @Test
  @Request
  public void testGetNumberOfProductGroupsAndArtifacts()
  {
    Assert.assertEquals(Integer.valueOf(1), collection.getNumberOfProductGroups());

    int documents = collection.getProducts().stream().mapToInt(p -> p.getDocuments().size()).sum();

    Assert.assertEquals(Integer.valueOf(documents), collection.getNumberOfProductArtifacts());

    collection.createProductIfNotExist("second_product");

    Assert.assertEquals(Integer.valueOf(2), collection.getNumberOfProductGroups());
  }

  /*
   * Image sets
   */

  @Test
  @Request
  public void testCreateImageSetIfNotExist()
  {
    // Give the document a location, so it is not read from the image
    source.setPoint(Area51DataSet.SITE_AREA_51.getGeoPoint());
    source.apply();

    AssignImageSetView view = new AssignImageSetView();
    view.setIsNew(true);
    view.setName("test_image_set");
    view.setCollectionId(collection.getOid());
    view.setDocumentId(source.getOid());

    ImageSet set = collection.createImageSetIfNotExist(view);

    try
    {
      List<ImageSet> sets = collection.getImageSets();

      Assert.assertEquals(1, sets.size());
      Assert.assertEquals(set.getOid(), sets.get(0).getOid());
      Assert.assertEquals("test_image_set", sets.get(0).getName());
      Assert.assertEquals(1, sets.get(0).getDocuments().size());
    }
    finally
    {
      set.delete();
    }
  }

  /*
   * Access control
   */

  @Test
  @Request
  public void testAddAccessFilterWithoutSession()
  {
    HashMap<String, Object> parameters = new HashMap<String, Object>();
    StringBuilder statement = new StringBuilder();

    UasComponent.addAccessFilter(parameters, statement);

    // Without a session only public components are visible
    Assert.assertTrue(statement.toString().startsWith(" WHERE "));
    Assert.assertEquals(Boolean.FALSE, parameters.get("isPrivate"));
    Assert.assertFalse(parameters.containsKey("owner"));
  }

  @Test
  public void testAddAccessFilterForAdmin()
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      HashMap<String, Object> parameters = new HashMap<String, Object>();
      StringBuilder statement = new StringBuilder();

      UasComponent.addAccessFilter(parameters, statement);

      // Admins see everything
      Assert.assertEquals("", statement.toString());
      Assert.assertTrue(parameters.isEmpty());
    });
  }

  @Test
  public void testAddAccessFilterForUser()
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      HashMap<String, Object> parameters = new HashMap<String, Object>();
      StringBuilder statement = new StringBuilder();

      UasComponent.addAccessFilter(parameters, statement);

      Assert.assertTrue(statement.toString().startsWith(" WHERE "));
      Assert.assertEquals(Boolean.FALSE, parameters.get("isPrivate"));
      Assert.assertEquals(Area51DataSet.USER_STANDARD.getServerObject().getOid(), parameters.get("owner"));
    });
  }

  @Test
  public void testGetWithAccessControl()
  {
    makePrivate(collection);

    String oid = collection.getOid();

    // The private collection is hidden from other users
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Assert.assertFalse(UasComponent.getWithAccessControl(oid).isPresent());

      // Public components are visible
      Assert.assertTrue(UasComponent.getWithAccessControl(mission.getOid()).isPresent());
    });

    // Admins see it
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      Assert.assertTrue(UasComponent.getWithAccessControl(oid).isPresent());
    });
  }

  @Test
  public void testGetWithAccessControlForOwner()
  {
    setOwner(collection, Area51DataSet.USER_STANDARD);
    makePrivate(collection);

    String oid = collection.getOid();

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Assert.assertTrue(UasComponent.getWithAccessControl(oid).isPresent());
    });
  }

  @Test
  public void testPrivateComponentHiddenInHierarchy()
  {
    makePrivate(mission);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
      Project project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();

      // The filtered methods leave out the private mission
      Assert.assertEquals(0, collection.getParents().size());
      Assert.assertEquals(0, project.getChildren().size());
      Assert.assertEquals(Long.valueOf(0L), project.getNumberOfChildren());

      // The unfiltered methods include it
      Assert.assertEquals(1, collection.getParents(false).size());
      Assert.assertEquals(3, collection.getAncestors(false).size());
    });
  }

  @Test
  public void testOnlyOwnerChangesVisibility()
  {
    setOwner(mission, Area51DataSet.USER_ADMIN);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Mission mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
      mission.setIsPrivate(true);

      try
      {
        mission.apply();

        Assert.fail("A user changed the visibility of a component they do not own");
      }
      catch (GenericException e)
      {
        // Expected
      }
    });

    Assert.assertFalse(reloadPrivate(mission.getOid()));
  }

  @Test
  public void testOnlyOwnerDeletes()
  {
    setOwner(collection, Area51DataSet.USER_ADMIN);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      try
      {
        Area51DataSet.COLLECTION_FISHBED.getServerObject().delete();

        Assert.fail("A user deleted a component they do not own");
      }
      catch (UasComponentDeleteException e)
      {
        // Expected
      }
    });

    Assert.assertNotNull(getCollection());
  }

  @Test
  public void testVisibilityOfComponentWithoutOwner()
  {
    // The test data has no owner, so only an admin may change its visibility
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Mission mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();

      Assert.assertNull(mission.getOwnerOid());

      mission.setIsPrivate(true);

      try
      {
        mission.apply();

        Assert.fail("A user changed the visibility of a component without an owner");
      }
      catch (GenericException e)
      {
        // Expected
      }
    });

    Assert.assertFalse(reloadPrivate(mission.getOid()));
  }

  @Test
  public void testDeleteComponentWithoutOwner()
  {
    // The test data has no owner, so only an admin may delete it
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

      Assert.assertNull(collection.getOwnerOid());

      try
      {
        collection.delete();

        Assert.fail("A user deleted a component without an owner");
      }
      catch (UasComponentDeleteException e)
      {
        // Expected
      }
    });

    Assert.assertNotNull(getCollection());
  }

  /*
   * Helpers for the tests above
   */

  private static Mission newMission(String name)
  {
    Mission child = new Mission();
    child.setName(name);
    child.setDescription(name);
    child.setGeoPoint(Area51DataSet.SITE_AREA_51.getGeoPoint());

    return child;
  }

  private static void deleteIfApplied(UasComponent component)
  {
    if (!component.isNew())
    {
      UasComponent applied = UasComponent.get(component.getOid());

      if (applied != null)
      {
        applied.delete();
      }
    }
  }

  @Request
  private static void makePrivate(UasComponent component)
  {
    UasComponent applied = UasComponent.get(component.getOid());
    applied.setIsPrivate(true);
    applied.apply(false);
  }

  @Request
  private static void setOwner(UasComponent component, TestUserInfo user)
  {
    UasComponent applied = UasComponent.get(component.getOid());
    applied.setOwner(user.getServerObject());
    applied.apply(false);
  }

  @Request
  private static boolean reloadPrivate(String oid)
  {
    return UasComponent.get(oid).isPrivate();
  }

  @Request
  private static Collection getCollection()
  {
    return Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }
}
