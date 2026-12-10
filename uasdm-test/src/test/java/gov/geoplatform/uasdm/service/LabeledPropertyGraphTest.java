/**
 * Copyright 2020 The Department of Interior
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package gov.geoplatform.uasdm.service;

import java.util.List;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.business.graph.EdgeObject;
import com.runwaysdk.business.graph.GraphQuery;
import com.runwaysdk.business.graph.VertexObject;
import com.runwaysdk.session.Request;
import com.runwaysdk.system.metadata.MdEdge;
import com.runwaysdk.system.metadata.MdVertex;

import gov.geoplatform.uasdm.AbstractLabelPropertyGraphTest;
import gov.geoplatform.uasdm.graph.SynchronizationEdge;
import net.geoprism.graph.GeoObjectTypeSnapshot;
import net.geoprism.graph.GraphTypeSnapshot;
import net.geoprism.graph.LabeledPropertyGraphTypeVersion;
import net.geoprism.registry.service.business.LabeledPropertyGraphTypeVersionBusinessServiceIF;

public class LabeledPropertyGraphTest extends AbstractLabelPropertyGraphTest
{
  @Autowired
  private LabeledPropertyGraphTypeVersionBusinessServiceIF vService;

  @Test
  @Request
  public void testSynchronization() throws Exception
  {
    LabeledPropertyGraphTypeVersion version = synchronization.getVersion();

    List<GeoObjectTypeSnapshot> vertices = this.vService.getTypes(version);

    Assert.assertEquals(11, vertices.size());

    List<GraphTypeSnapshot> edges = this.vService.getGraphSnapshots(version);

    Assert.assertEquals(1, edges.size());

    // Test that the database instance is populated
    GeoObjectTypeSnapshot graphVertex = vertices.get(0);
    MdVertex mdVertex = graphVertex.getGraphMdVertex();

    GraphTypeSnapshot graphEdge = edges.get(0);
    MdEdge mdEdge = graphEdge.getGraphMdEdge();

    List<VertexObject> results = new GraphQuery<VertexObject>("SELECT FROM " + mdVertex.getDbClassName()).getResults();

    Assert.assertEquals(13, results.size());

    VertexObject result = results.get(0);

    List<VertexObject> children = result.getChildren(mdEdge.definesType(), VertexObject.class);

    Assert.assertEquals(2, children.size());

    SynchronizationEdge edge = SynchronizationEdge.get(version);

    Assert.assertNotNull(edge);

    List<EdgeObject> siteEdges = new GraphQuery<EdgeObject>("SELECT FROM " + edge.getGraphEdge().getDbClassName()).getResults();

    Assert.assertEquals(1, siteEdges.size());
  }

}
