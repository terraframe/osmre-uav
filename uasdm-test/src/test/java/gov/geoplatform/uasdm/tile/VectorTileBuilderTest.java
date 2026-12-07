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
package gov.geoplatform.uasdm.tile;

import org.junit.Assert;
import org.junit.Test;

import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.LPGGeometry.PostgisVectorTileBuilder;
import net.geoprism.graph.LabeledPropertyGraphSynchronizationQuery;

public class VectorTileBuilderTest extends AbstractSpringTest
{
  @Test
  @Request
  public void testBuildTile()
  {
    LabeledPropertyGraphSynchronizationQuery query = new LabeledPropertyGraphSynchronizationQuery(new QueryFactory());
    query.getIterator().getAll().forEach(synchronization -> {
      
      String versionOid = synchronization.getVersionOid();

      PostgisVectorTileBuilder builder = new PostgisVectorTileBuilder(versionOid, "Region");
      byte[] tile = builder.write(6, 14, 24);

      Assert.assertTrue(tile.length > 0);      
    });
        
  }
}
