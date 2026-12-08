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
