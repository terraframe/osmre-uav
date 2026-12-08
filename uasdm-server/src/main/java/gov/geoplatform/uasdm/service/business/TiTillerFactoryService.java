package gov.geoplatform.uasdm.service.business;

import gov.geoplatform.uasdm.cog.StacTiTillerProxy;
import gov.geoplatform.uasdm.cog.TiTillerProxy;

public interface TiTillerFactoryService
{

  TiTillerProxy create();

  StacTiTillerProxy createStacProxy(String url, String assets);

  StacTiTillerProxy createStacProxy(String url, String assets, Boolean multispectral, Boolean thermal, Boolean hillshade);

}