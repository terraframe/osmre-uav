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

import java.util.Date;
import java.util.List;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.business.graph.GraphQuery;
import com.runwaysdk.business.graph.VertexObject;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.mock.MockRegistryConnectionBuilder;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.view.CollectionCriteria;
import gov.geoplatform.uasdm.view.CollectionCriteria.Condition;
import gov.geoplatform.uasdm.view.ComponentProductDTO;
import net.geoprism.graph.LabeledPropertyGraphSynchronization;
import net.geoprism.registry.lpg.adapter.RegistryConnectorFactory;
import net.geoprism.registry.service.business.LabeledPropertyGraphSynchronizationBusinessServiceIF;

/**
 * Tests {@link Product#getProducts(CollectionCriteria)}, which lists the
 * products of the collections below a location of a labeled property graph.
 * Each test synchronizes the graph from the mock registry, as
 * LabeledPropertyGraphTest does. The synchronization links the location to the
 * Area51 site.
 */
public class ProductCriteriaTest extends Area51DataTest
{
  @Autowired
  private LabeledPropertyGraphSynchronizationBusinessServiceIF service;

  private LabeledPropertyGraphSynchronization                  synchronization;

  /**
   * The uid of the location the site is linked to
   */
  private String                                               uid;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    RegistryConnectorFactory.setBuilder(new MockRegistryConnectionBuilder());

    // The synchronization needs a user session
    this.execute(() -> {
      LabeledPropertyGraphSynchronization synchronization = new LabeledPropertyGraphSynchronization();
      synchronization.setUrl("https://localhost:8443/georegistry/");
      synchronization.setRemoteType("TEST");
      synchronization.getDisplayLabel().setValue("Test");
      synchronization.setRemoteEntry("TEST");
      synchronization.setForDate(new Date());
      synchronization.setRemoteVersion("TEST");
      synchronization.setVersionNumber(0);
      synchronization.apply();

      this.synchronization = synchronization;

      this.service.execute(synchronization);

      SynchronizationEdge edge = SynchronizationEdge.get(synchronization.getVersion());

      List<VertexObject> locations = new GraphQuery<VertexObject>("SELECT EXPAND(out) FROM " + edge.getGraphEdge().getDbClassName()).getResults();

      Assert.assertEquals(1, locations.size());

      this.uid = locations.get(0).getObjectValue("uid");
    });
  }

  /**
   * Not a request itself: the synchronization is deleted in its own session
   * request before the test data is torn down
   */
  @Override
  @After
  public void tearDown()
  {
    if (this.synchronization != null)
    {
      String oid = this.synchronization.getOid();

      // The synchronization takes long enough for the session to expire
      testData.logOut();
      testData.logIn();

      this.execute(() -> {
        this.service.delete(LabeledPropertyGraphSynchronization.get(oid));
      });
    }

    super.tearDown();
  }

  private void execute(TestDataSet.RequestExecutor executor)
  {
    try
    {
      testData.execute(executor);
    }
    catch (RuntimeException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      throw new RuntimeException(e);
    }
  }

  private CollectionCriteria criteria(String sortField)
  {
    CollectionCriteria criteria = new CollectionCriteria();
    criteria.setHierarchy(this.synchronization.getOid());
    criteria.setUid(this.uid);
    criteria.setSortField(sortField);
    criteria.setSortOrder("ASC");

    return criteria;
  }

  private static void assertProduct(List<ComponentProductDTO> results)
  {
    Assert.assertEquals(1, results.size());

    ComponentProductDTO result = results.get(0);

    Assert.assertEquals(Area51DataSet.COLLECTION_FISHBED.getServerObject().getOid(), result.getComponent().getOid());
    Assert.assertEquals(1, result.getProducts().size());
    Assert.assertEquals(Area51DataSet.PRODUCT.getServerObject().getOid(), result.getProducts().iterator().next().getOid());
  }

  @Test
  @Request
  public void testGetProducts()
  {
    assertProduct(Product.getProducts(this.criteria("name")));
  }

  @Test
  @Request
  public void testSortFields()
  {
    // Each supported sort, including those on the collection metadata
    for (String sortField : new String[] { "name", "collectionDate", "sensor", "serialNumber", "faaNumber" })
    {
      assertProduct(Product.getProducts(this.criteria(sortField)));
    }
  }

  @Test
  @Request
  public void testOrganizationCondition()
  {
    CollectionCriteria criteria = this.criteria("name");
    criteria.getConditions().add(new Condition("organization", Area51DataSet.ORGANIZATION.getCode()));

    assertProduct(Product.getProducts(criteria));

    criteria = this.criteria("name");
    criteria.getConditions().add(new Condition("organization", "NOT_AN_ORGANIZATION"));

    Assert.assertEquals(0, Product.getProducts(criteria).size());
  }

  @Test
  @Request
  public void testMetadataCondition()
  {
    CollectionCriteria criteria = this.criteria("name");
    criteria.getConditions().add(new Condition("sensor", Area51DataSet.SENSOR.getName()));

    assertProduct(Product.getProducts(criteria));

    criteria = this.criteria("name");
    criteria.getConditions().add(new Condition("sensor", "Not a sensor"));

    Assert.assertEquals(0, Product.getProducts(criteria).size());
  }

  @Test
  @Request
  public void testPrivateCollectionHidden()
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setIsPrivate(true);
    collection.apply(false);

    // Without a session only public collections are listed
    Assert.assertEquals(0, Product.getProducts(this.criteria("name")).size());
  }
}
