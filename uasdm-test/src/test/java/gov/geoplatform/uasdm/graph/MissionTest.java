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
import java.util.stream.Collectors;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import com.runwaysdk.dataaccess.MdEdgeDAOIF;
import com.runwaysdk.dataaccess.metadata.graph.MdEdgeDAO;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.bus.AllPrivilegeType;
import gov.geoplatform.uasdm.bus.DuplicateComponentException;
import gov.geoplatform.uasdm.model.EdgeType;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.view.AttributeType;
import gov.geoplatform.uasdm.view.SiteObject;
import gov.geoplatform.uasdm.view.SiteObjectsResultSet;

public class MissionTest extends Area51DataTest
{
  private Site       site;

  private Project    project;

  private Mission    mission;

  private Collection collection;

  @Before
  @Request
  @Override
  public void setUp()
  {
    super.setUp();

    site = (Site) Area51DataSet.SITE_AREA_51.getServerObject();
    project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();
    mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }

  /*
   * Creating children
   */

  @Test
  @Request
  public void testCreateDefaultChild()
  {
    Collection child = mission.createDefaultChild();

    Assert.assertNotNull(child);
    Assert.assertTrue(child.isNew());
    Assert.assertEquals(Boolean.FALSE, child.getHasAllZip());

    List<AllPrivilegeType> privileges = child.getPrivilegeType();

    Assert.assertEquals(1, privileges.size());
    Assert.assertEquals(AllPrivilegeType.AGENCY, privileges.get(0));
  }

  @Test
  @Request
  public void testCreateChild()
  {
    Assert.assertTrue(mission.createChild(Collection.CLASS) instanceof Collection);
    Assert.assertTrue(mission.createChild(null) instanceof Collection);
  }

  /*
   * Applying and deleting
   */

  @Test
  @Request
  public void testApplyWithParent()
  {
    Mission child = newMission("New Mission!");

    try
    {
      child.applyWithParent(project);

      String key = project.getS3location() + "newmission/";

      // The folder name is made safe and the S3 location is under the project
      Assert.assertEquals("newmission", child.getFolderName());
      Assert.assertEquals(key, child.getS3location());

      // Both the mission folder and its accessible support folder are created
      Mockito.verify(this.remoteFileService).createFolder(key);
      Mockito.verify(this.remoteFileService).createFolder(key + Mission.ACCESSIBLE_SUPPORT + "/");

      // The mission is linked to the project
      Assert.assertEquals(child.getOid(), project.getChild("New Mission!").getOid());
      Assert.assertEquals(project.getOid(), child.getParents().get(0).getOid());

      Mission applied = Mission.get(child.getOid());

      Assert.assertNotNull(applied);
      Assert.assertEquals("Contracting office", applied.getContractingOffice());
      Assert.assertEquals("Vendor", applied.getVendor());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  @Request
  public void testApplyWithParentExistingMission()
  {
    mission.setDescription("Updated description");
    mission.applyWithParent(null);

    Assert.assertEquals("Updated description", Mission.get(mission.getOid()).getDescription());

    // No folders are created when an existing mission is updated
    Mockito.verify(this.remoteFileService, Mockito.never()).createFolder(ArgumentMatchers.anyString());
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

      Assert.fail("A mission with a duplicate folder name was created");
    }
    catch (DuplicateComponentException e)
    {
      Assert.assertEquals(project.getName(), e.getParentName());
      Assert.assertEquals(mission.getFolderName(), e.getChildName());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  @Request
  public void testDelete()
  {
    Mission child = newMission("Deleted Mission");

    try
    {
      child.applyWithParent(project);

      String key = child.getS3location();

      Mission.get(child.getOid()).delete();

      Assert.assertNull(Mission.get(child.getOid()));
      Assert.assertNull(project.getChild("Deleted Mission"));

      // Both the mission folder and its accessible support folder are deleted
      Mockito.verify(this.remoteFileService).deleteObjects(ArgumentMatchers.eq(key), ArgumentMatchers.any());
      Mockito.verify(this.remoteFileService).deleteObjects(ArgumentMatchers.eq(key + Mission.ACCESSIBLE_SUPPORT + "/"), ArgumentMatchers.any());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  /*
   * Site objects
   */

  @Test
  @Request
  public void testGetSiteObjects()
  {
    SiteObjectsResultSet results = mission.getSiteObjects(null, 1L, 20L);

    Assert.assertNull(results.getFolder());
    Assert.assertEquals(Long.valueOf(1L), results.getPageNumber());
    Assert.assertEquals(Long.valueOf(20L), results.getPageSize());
    Assert.assertEquals(Long.valueOf(1L), results.getTotalObjects());

    List<SiteObject> objects = results.getObjects();

    Assert.assertEquals(1, objects.size());

    // The top level only contains the accessible support folder
    SiteObject object = objects.get(0);

    Assert.assertEquals(mission.getOid() + "-" + Mission.ACCESSIBLE_SUPPORT, object.getId());
    Assert.assertEquals(Mission.ACCESSIBLE_SUPPORT, object.getName());
    Assert.assertEquals(mission.getOid(), object.getComponentId());
    Assert.assertEquals(mission.getS3location() + Mission.ACCESSIBLE_SUPPORT + "/", object.getKey());
    Assert.assertEquals(SiteObject.FOLDER, object.getType());
  }

  @Test
  @Request
  public void testGetSiteObjectsFolder()
  {
    // The mission has no documents of its own
    SiteObjectsResultSet results = mission.getSiteObjects(ImageryComponent.RAW, 1L, 20L);

    Assert.assertEquals(ImageryComponent.RAW, results.getFolder());
    Assert.assertEquals(Long.valueOf(0L), results.getTotalObjects());
    Assert.assertEquals(0, results.getObjects().size());
  }

  /*
   * Hierarchy
   */

  @Test
  @Request
  public void testGetParents()
  {
    List<UasComponentIF> parents = mission.getParents();

    Assert.assertEquals(1, parents.size());
    Assert.assertEquals(project.getOid(), parents.get(0).getOid());
  }

  @Test
  @Request
  public void testGetAncestors()
  {
    List<UasComponentIF> ancestors = mission.getAncestors(false);

    Assert.assertEquals(2, ancestors.size());
    Assert.assertEquals(project.getOid(), ancestors.get(0).getOid());
    Assert.assertEquals(site.getOid(), ancestors.get(1).getOid());
  }

  @Test
  @Request
  public void testGetChildren()
  {
    List<UasComponentIF> children = mission.getChildren();

    Assert.assertEquals(1, children.size());
    Assert.assertEquals(collection.getOid(), children.get(0).getOid());
  }

  @Test
  @Request
  public void testGetParentMdEdge()
  {
    Assert.assertEquals(EdgeType.PROJECT_HAS_MISSION, mission.getParentMdEdge().definesType());
  }

  @Test
  @Request
  public void testGetChildMdEdge()
  {
    Assert.assertEquals(EdgeType.MISSION_HAS_COLLECTION, mission.getChildMdEdge().definesType());
  }

  @Test
  @Request
  public void testGetTasks()
  {
    Assert.assertEquals(0, mission.getTasks().size());
  }

  @Test
  @Request
  public void testExpandClause()
  {
    final MdEdgeDAOIF mdEdge = MdEdgeDAO.getMdEdgeDAO(EdgeType.MISSION_HAS_COLLECTION);

    List<String> clause = Mission.expandClause();

    Assert.assertEquals(1, clause.size());
    Assert.assertEquals("OUT('" + mdEdge.getDBClassName() + "')", clause.get(0));
    Assert.assertEquals(clause, mission.buildProductExpandClause());
  }

  /*
   * Metadata
   */

  @Test
  @Request
  public void testAttributes()
  {
    List<String> names = mission.attributes().stream().map(AttributeType::getName).collect(Collectors.toList());

    Assert.assertTrue(names.contains(UasComponent.NAME));
    Assert.assertTrue(names.contains(UasComponent.FOLDERNAME));
    Assert.assertTrue(names.contains(Mission.CONTRACTINGOFFICE));
    Assert.assertTrue(names.contains(Mission.VENDOR));
  }

  @Test
  @Request
  public void testSolrFields()
  {
    Assert.assertEquals("missionId", mission.getSolrIdField());
    Assert.assertEquals("missionName", mission.getSolrNameField());
  }

  /*
   * Helpers for the tests above
   */

  private static Mission newMission(String name)
  {
    Mission child = new Mission();
    child.setName(name);
    child.setDescription(name);
    child.setContractingOffice("Contracting office");
    child.setVendor("Vendor");

    return child;
  }

  private static void deleteIfApplied(UasComponent component)
  {
    // Look the component up by oid instead of checking isNew(): the in-memory
    // object can still report being new after applyWithParent has committed it
    UasComponent applied = UasComponent.get(component.getOid());

    if (applied != null)
    {
      applied.delete();
    }
  }
}
