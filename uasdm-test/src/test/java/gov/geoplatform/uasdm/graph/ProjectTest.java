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
import org.mockito.Mockito;

import com.runwaysdk.dataaccess.MdEdgeDAOIF;
import com.runwaysdk.dataaccess.metadata.graph.MdEdgeDAO;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.bus.DuplicateComponentException;
import gov.geoplatform.uasdm.model.EdgeType;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.view.AttributeType;

public class ProjectTest extends Area51DataTest
{
  private Site    site;

  private Project project;

  private Mission mission;

  @Before
  @Request
  @Override
  public void setUp()
  {
    super.setUp();

    site = (Site) Area51DataSet.SITE_AREA_51.getServerObject();
    project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();
    mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
  }

  /*
   * Creating children
   */

  @Test
  @Request
  public void testCreateDefaultChild()
  {
    Mission child = project.createDefaultChild();

    Assert.assertNotNull(child);
    Assert.assertTrue(child.isNew());
  }

  @Test
  @Request
  public void testCreateMission()
  {
    Mission child = project.createMission();

    Assert.assertNotNull(child);
    Assert.assertTrue(child.isNew());
  }

  @Test
  @Request
  public void testCreateImagery()
  {
    Imagery child = project.createImagery();

    Assert.assertNotNull(child);
    Assert.assertTrue(child.isNew());
  }

  @Test
  @Request
  public void testCreateChild()
  {
    // Any type other than imagery creates a mission
    Assert.assertTrue(project.createChild(Mission.CLASS) instanceof Mission);
    Assert.assertTrue(project.createChild(null) instanceof Mission);
  }

  /*
   * Applying
   */

  @Test
  @Request
  public void testApplyWithParent()
  {
    Project child = newProject("New Project!");

    try
    {
      child.applyWithParent(site);

      // The folder name is made safe and the S3 location is under the site
      Assert.assertEquals("newproject", child.getFolderName());
      Assert.assertEquals(site.getS3location() + "newproject/", child.getS3location());

      Mockito.verify(this.remoteFileService).createFolder(site.getS3location() + "newproject/");

      // The project is linked to the site
      Assert.assertEquals(child.getOid(), site.getChild("New Project!").getOid());
      Assert.assertEquals(site.getOid(), child.getParents().get(0).getOid());

      Project applied = Project.get(child.getOid());

      Assert.assertNotNull(applied);
      Assert.assertEquals("NP", applied.getShortName());
      Assert.assertEquals("TEST", applied.getProjectType());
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
    Project child = newProject("Duplicate");
    child.setFolderName(project.getFolderName());

    try
    {
      child.applyWithParent(site);

      Assert.fail("A project with a duplicate folder name was created");
    }
    catch (DuplicateComponentException e)
    {
      Assert.assertEquals(site.getName(), e.getParentName());
      Assert.assertEquals(project.getFolderName(), e.getChildName());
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
    Project child = newProject("Deleted Project");

    try
    {
      child.applyWithParent(site);

      Mission grandchild = new Mission();
      grandchild.setName("Deleted Mission");
      grandchild.setGeoPoint(Area51DataSet.SITE_AREA_51.getGeoPoint());
      grandchild.applyWithParent(child);

      Project.get(child.getOid()).delete();

      // Deleting a project deletes its missions and its S3 folder
      Assert.assertNull(Project.get(child.getOid()));
      Assert.assertNull(Mission.get(grandchild.getOid()));
      Assert.assertNull(site.getChild("Deleted Project"));
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  /*
   * Hierarchy
   */

  @Test
  @Request
  public void testGetParents()
  {
    List<UasComponentIF> parents = project.getParents();

    Assert.assertEquals(1, parents.size());
    Assert.assertEquals(site.getOid(), parents.get(0).getOid());
  }

  @Test
  @Request
  public void testGetAncestors()
  {
    List<UasComponentIF> ancestors = project.getAncestors(false);

    Assert.assertEquals(1, ancestors.size());
    Assert.assertEquals(site.getOid(), ancestors.get(0).getOid());
  }

  @Test
  @Request
  public void testGetChildren()
  {
    List<UasComponentIF> children = project.getChildren();

    Assert.assertEquals(1, children.size());
    Assert.assertEquals(mission.getOid(), children.get(0).getOid());
  }

  @Test
  @Request
  public void testGetParentMdEdge()
  {
    Assert.assertEquals(EdgeType.SITE_HAS_PROJECT, project.getParentMdEdge().definesType());
  }

  @Test
  @Request
  public void testGetChildMdEdge()
  {
    Assert.assertEquals(EdgeType.PROJECT_HAS_MISSION, project.getChildMdEdge().definesType());
  }

  @Test
  @Request
  public void testGetTasks()
  {
    Assert.assertEquals(0, project.getTasks().size());
  }

  @Test
  @Request
  public void testExpandClause()
  {
    final MdEdgeDAOIF mdEdge = MdEdgeDAO.getMdEdgeDAO(EdgeType.PROJECT_HAS_MISSION);

    List<String> clause = Project.expandClause();
    List<String> missionClause = Mission.expandClause();

    Assert.assertEquals(missionClause.size() + 1, clause.size());
    Assert.assertEquals("OUT('" + mdEdge.getDBClassName() + "')", clause.get(0));
    Assert.assertEquals(missionClause, clause.subList(1, clause.size()));
    Assert.assertEquals(clause, project.buildProductExpandClause());
  }

  /*
   * Metadata
   */

  @Test
  @Request
  public void testAttributes()
  {
    List<String> names = project.attributes().stream().map(AttributeType::getName).collect(Collectors.toList());

    Assert.assertTrue(names.contains(UasComponent.NAME));
    Assert.assertTrue(names.contains(UasComponent.FOLDERNAME));
    Assert.assertTrue(names.contains(Project.SHORTNAME));
    Assert.assertTrue(names.contains(Project.RESTRICTED));
    Assert.assertTrue(names.contains(Project.SUNSETDATE));
    Assert.assertTrue(names.contains(Project.PROJECTTYPE));
  }

  @Test
  @Request
  public void testSolrFields()
  {
    Assert.assertEquals("projectId", project.getSolrIdField());
    Assert.assertEquals("projectName", project.getSolrNameField());
  }

  /*
   * Helpers for the tests above
   */

  private static Project newProject(String name)
  {
    Project child = new Project();
    child.setName(name);
    child.setDescription(name);
    child.setShortName("NP");
    child.setProjectType("TEST");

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
