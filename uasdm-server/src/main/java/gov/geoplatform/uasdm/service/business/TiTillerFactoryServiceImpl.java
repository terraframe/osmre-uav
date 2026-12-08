package gov.geoplatform.uasdm.service.business;

import org.springframework.stereotype.Service;

import gov.geoplatform.uasdm.cog.StacTiTillerProxy;
import gov.geoplatform.uasdm.cog.TiTillerProxy;

@Service
public class TiTillerFactoryServiceImpl implements TiTillerFactoryService
{
  @Override
  public TiTillerProxy create()
  {
    return new TiTillerProxy();
  }

  @Override
  public StacTiTillerProxy createStacProxy(String url, String assets)
  {
    return new StacTiTillerProxy(url, assets);
  }

  @Override
  public StacTiTillerProxy createStacProxy(String url, String assets, Boolean multispectral, Boolean thermal, Boolean hillshade)
  {
    return new StacTiTillerProxy(url, assets, multispectral, thermal, hillshade);
  }

}
