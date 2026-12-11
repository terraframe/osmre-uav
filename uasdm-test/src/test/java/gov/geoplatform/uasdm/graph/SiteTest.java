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
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.bus.DuplicateSiteException;
import gov.geoplatform.uasdm.model.EdgeType;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.model.SiteIF;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.view.AttributeType;
import gov.geoplatform.uasdm.view.Option;
import gov.geoplatform.uasdm.view.SiteItem;
import net.geoprism.registry.graph.GraphOrganization;
import net.geoprism.registry.model.ServerOrganization;

public class SiteTest extends Area51DataTest
{
  private Site    site;

  private Project project;

  @Before
  @Request
  @Override
  public void setUp()
  {
    super.setUp();

    site = (Site) Area51DataSet.SITE_AREA_51.getServerObject();
    project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();
  }

  /*
   * Organization
   */

  @Test
  @Request
  public void testGetOrganization()
  {
    GraphOrganization organization = site.getOrganization();

    Assert.assertNotNull(organization);
    Assert.assertEquals(Area51DataSet.ORGANIZATION.getServerObject().getGraphOrganization().getOid(), organization.getOid());
  }

  @Test
  @Request
  public void testGetServerOrganization()
  {
    ServerOrganization organization = site.getServerOrganization();

    Assert.assertNotNull(organization);
    Assert.assertEquals(Area51DataSet.ORGANIZATION.getCode(), organization.getCode());
  }

  @Test
  @Request
  public void testApplyWithoutOrganization()
  {
    Site child = new Site();
    child.setName("No Organization");
    child.setFolderName("noorganization");
    child.setGeoPoint(Area51DataSet.SITE_AREA_51.getGeoPoint());

    try
    {
      child.apply();

      Assert.fail("A site without an organization was applied");
    }
    catch (GenericException e)
    {
      Assert.assertEquals("Organization is a required field.", e.getUserMessage());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  /*
   * Applying
   */

  @Test
  @Request
  public void testApplyWithParent()
  {
    Site child = newSite("New Site!");

    try
    {
      child.applyWithParent(null);

      // The folder name is made safe and the S3 location is at the root
      Assert.assertEquals("newsite", child.getFolderName());
      Assert.assertEquals("newsite/", child.getS3location());

      Mockito.verify(this.remoteFileService).createFolder("newsite/");

      Site applied = Site.get(child.getOid());

      Assert.assertNotNull(applied);
      Assert.assertEquals("New Site!", applied.getName());
      Assert.assertEquals(site.getOrganization().getOid(), applied.getOrganization().getOid());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  @Request
  public void testApplyWithParentDuplicateName()
  {
    Site child = newSite(site.getName());
    child.setFolderName("duplicatesite");

    try
    {
      child.applyWithParent(null);

      Assert.fail("A site with a duplicate name was created");
    }
    catch (DuplicateSiteException e)
    {
      Assert.assertEquals(site.getName(), e.getFolderName());
    }
    finally
    {
      deleteIfApplied(child);
    }
  }

  @Test
  @Request
  public void testApplyWithParentExistingSite()
  {
    // The duplicate name check only applies to new sites
    site.setDescription("Updated description");
    site.applyWithParent(null);

    Assert.assertEquals("Updated description", Site.get(site.getOid()).getDescription());
  }

  @Test
  @Request
  public void testIsDuplicateSiteName()
  {
    // A new site with the name of an existing site
    Assert.assertTrue(Site.isDuplicateSiteName(null, site.getName()));

    // The existing site is not a duplicate of itself
    Assert.assertFalse(Site.isDuplicateSiteName(site.getOid(), site.getName()));

    // A name which isn't used
    Assert.assertFalse(Site.isDuplicateSiteName(null, "Unused site name"));
  }

  @Test
  @Request
  public void testNeedsUpdate()
  {
    Assert.assertFalse(site.needsUpdate());

    site.setDescription("A change which doesn't need an update");

    Assert.assertFalse(site.needsUpdate());

    // Setting an attribute to its current value doesn't modify it, so clear
    // the organization to change it
    site.setValue(Site.ORGANIZATION, null);

    Assert.assertTrue(site.needsUpdate());

    // Changing the bureau also needs an update
    Site reloaded = Site.get(site.getOid());
    reloaded.setValue(Site.BUREAU, null);

    Assert.assertTrue(reloaded.needsUpdate());
  }

  /*
   * Hierarchy
   */

  @Test
  @Request
  public void testGetParents()
  {
    Assert.assertEquals(0, site.getParents().size());
  }

  @Test
  @Request
  public void testGetAncestors()
  {
    Assert.assertEquals(0, site.getAncestors(true).size());
    Assert.assertEquals(0, site.getAncestors(false).size());
  }

  @Test(expected = UnsupportedOperationException.class)
  @Request
  public void testGetParentMdEdge()
  {
    site.getParentMdEdge();
  }

  @Test
  @Request
  public void testGetChildMdEdge()
  {
    Assert.assertEquals(EdgeType.SITE_HAS_PROJECT, site.getChildMdEdge().definesType());
  }

  @Test
  @Request
  public void testGetChildren()
  {
    Assert.assertEquals(1, site.getChildren().size());
    Assert.assertEquals(project.getOid(), site.getChildren().get(0).getOid());
  }

  @Test
  @Request
  public void testCreateDefaultChild()
  {
    Project child = site.createDefaultChild();

    Assert.assertNotNull(child);
    Assert.assertTrue(child.isNew());
  }

  @Test
  @Request
  public void testGetTasks()
  {
    Assert.assertEquals(0, site.getTasks().size());
  }

  @Test
  @Request
  public void testExpandClause()
  {
    final MdEdgeDAOIF mdEdge = MdEdgeDAO.getMdEdgeDAO(EdgeType.SITE_HAS_PROJECT);

    List<String> clause = Site.expandClause();
    List<String> projectClause = Project.expandClause();

    Assert.assertEquals(projectClause.size() + 1, clause.size());
    Assert.assertEquals("OUT('" + mdEdge.getDBClassName() + "')", clause.get(0));
    Assert.assertEquals(projectClause, clause.subList(1, clause.size()));
    Assert.assertEquals(clause, site.buildProductExpandClause());
  }

  /*
   * Metadata
   */

  @Test
  @Request
  public void testAttributes()
  {
    List<String> names = site.attributes().stream().map(AttributeType::getName).collect(Collectors.toList());

    Assert.assertTrue(names.contains(UasComponent.NAME));
    Assert.assertTrue(names.contains(UasComponent.FOLDERNAME));
    Assert.assertTrue(names.contains(Site.ORGANIZATION));
    Assert.assertTrue(names.contains(Site.GEOPOINT));
  }

  @Test
  @Request
  public void testSolrFields()
  {
    Assert.assertEquals("siteId", site.getSolrIdField());
    Assert.assertEquals("siteName", site.getSolrNameField());
  }

  @Test
  public void testGetBureauOptions()
  {
    List<Option> options = Site.getBureauOptions();

    Assert.assertTrue(options.size() > 0);
  }

  /*
   * Queries
   */

  @Test
  @Request
  public void testGetAll()
  {
    List<Site> sites = Site.getAll();

    Assert.assertTrue(sites.stream().anyMatch(s -> s.getOid().equals(site.getOid())));
  }

  @Test
  @Request
  public void testGetSites()
  {
    List<SiteIF> sites = Site.getSites(null, null, 20, 1);

    Assert.assertTrue(sites.stream().anyMatch(s -> s.getOid().equals(site.getOid())));
  }

  @Test
  public void testGetSitesPage()
  {
    final String siteOid = site.getOid();

    // Converting to a SiteItem checks permissions, so it needs a user session
    execute(() -> {
      Page<SiteItem> page = Site.getSitesPage(null, null, 20, 1);

      Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
      Assert.assertEquals(Integer.valueOf(20), page.getPageSize());
      Assert.assertTrue(page.getCount() >= 1);
      Assert.assertTrue(page.getResults().stream().anyMatch(s -> s.getId().equals(siteOid)));
    });
  }

  @Test
  public void testGetSitesPageDefaults()
  {
    execute(() -> {
      // Missing or invalid paging values fall back to the first page of 20
      Page<SiteItem> page = Site.getSitesPage(null, null, null, null);

      Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
      Assert.assertEquals(Integer.valueOf(20), page.getPageSize());

      page = Site.getSitesPage(null, null, -5, 0);

      Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
      Assert.assertEquals(Integer.valueOf(20), page.getPageSize());
    });
  }

  /*
   * Helpers for the tests above
   */

  private static Site newSite(String name)
  {
    Site child = new Site();
    child.setName(name);
    child.setDescription(name);
    child.setOrganization(Area51DataSet.ORGANIZATION.getServerObject().getGraphOrganization());
    child.setGeoPoint(Area51DataSet.SITE_AREA_51.getGeoPoint());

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
