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
package gov.geoplatform.uasdm.service.business;

import gov.geoplatform.uasdm.cog.StacTiTillerProxy;
import gov.geoplatform.uasdm.cog.TiTillerProxy;
import gov.geoplatform.uasdm.mock.MockStacTiTillerProxy;
import gov.geoplatform.uasdm.mock.MockTiTillerProxy;

/**
 * Creates TiTiler proxies which return fixed responses instead of calling a
 * TiTiler server.
 */
public class MockTiTillerFactoryService implements TiTillerFactoryService
{

  @Override
  public TiTillerProxy create()
  {
    return new MockTiTillerProxy();
  }

  @Override
  public StacTiTillerProxy createStacProxy(String url, String assets)
  {
    return new MockStacTiTillerProxy(url, assets);
  }

  @Override
  public StacTiTillerProxy createStacProxy(String url, String assets, Boolean multispectral, Boolean thermal, Boolean hillshade)
  {
    return new MockStacTiTillerProxy(url, assets, multispectral, thermal, hillshade);
  }

}
