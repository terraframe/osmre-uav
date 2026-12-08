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
package gov.geoplatform.uasdm.mock;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.util.MultiValueMap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.runwaysdk.dataaccess.ProgrammingErrorException;

import gov.geoplatform.uasdm.cog.StacTiTillerProxy;
import gov.geoplatform.uasdm.cog.model.TiTilerStacInfo;
import gov.geoplatform.uasdm.cog.model.TiTilerStacStatistics;

/**
 * STAC TiTiler proxy for tests which never contacts a TiTiler server. Every call
 * returns a fixed response for the url and assets it was created with.
 *
 * The STAC info describes each requested asset as a three band (red, green,
 * blue) image, and the statistics give every band the range
 * {@link #BAND_MIN}..{@link #BAND_MAX}.
 */
public class MockStacTiTillerProxy extends StacTiTillerProxy
{
  public static final double BAND_MIN = 0.0;

  public static final double BAND_MAX = 255.0;

  private static final String[] BANDS = { "b1", "b2", "b3" };

  private final String url;

  private final String assets;

  public MockStacTiTillerProxy(String url, String assets)
  {
    this(url, assets, false, false, false);
  }

  public MockStacTiTillerProxy(String url, String assets, Boolean multispectral, Boolean thermal, Boolean hillshade)
  {
    super(url, assets, multispectral, thermal, hillshade);

    this.url = url;
    this.assets = assets;
  }

  /**
   * Returns a 1x1 PNG.
   */
  @Override
  public InputStream tiles(String matrixSetId, Integer z, Integer x, Integer y, Integer scale, String format, MultiValueMap<String, String> queryParams)
  {
    return MockTiTillerProxy.createPng();
  }

  /**
   * Returns a minimal tilejson document whose tile url points at the given
   * context path, as the real proxy's does after it rewrites TiTiler's urls.
   */
  @Override
  public JSONObject tilejson(String contextPath)
  {
    JSONObject json = new JSONObject();
    json.put("tilejson", "2.2.0");
    json.put("version", "1.0.0");
    json.put("scheme", "xyz");
    json.put("tiles", new JSONArray().put(contextPath + "/stac/tiles/WebMercatorQuad/{z}/{x}/{y}@1x?url=" + this.url + "&assets=" + this.assets));
    json.put("minzoom", 0);
    json.put("maxzoom", 24);
    json.put("bounds", MockTiTillerProxy.BOUNDING_BOX.toJSON());

    return json;
  }

  @Override
  public Optional<TiTilerStacInfo> getStacInfo()
  {
    return Optional.of(this.read(this.createStacInfoJson(), TiTilerStacInfo.class));
  }

  @Override
  public Optional<TiTilerStacStatistics> getStacStatistics()
  {
    return Optional.of(this.read(this.createStacStatisticsJson(), TiTilerStacStatistics.class));
  }

  /**
   * Returns an empty response, so nothing inherited from TiTillerProxy can reach
   * a TiTiler server.
   */
  @Override
  public InputStream authenticatedInvokeURL(URI endpoint, String resourcePath, Map<String, List<String>> parameters)
  {
    return new ByteArrayInputStream(new byte[0]);
  }

  /**
   * The /stac/info response: one entry per requested asset.
   */
  private JSONObject createStacInfoJson()
  {
    JSONObject json = new JSONObject();

    for (String asset : this.getAssetNames())
    {
      JSONArray bandMetadata = new JSONArray();

      for (String band : BANDS)
      {
        bandMetadata.put(new JSONArray().put(band).put(new JSONObject()));
      }

      JSONObject info = new JSONObject();
      info.put("bounds", MockTiTillerProxy.BOUNDING_BOX.toJSON());
      info.put("minzoom", 0);
      info.put("maxzoom", 24);
      info.put("band_metadata", bandMetadata);
      info.put("dtype", "uint8");
      info.put("colorinterp", new JSONArray().put("red").put("green").put("blue"));

      json.put(asset, info);
    }

    return json;
  }

  /**
   * The /stac/statistics response: one entry per band of each requested asset,
   * keyed as "{asset}_{band}".
   */
  private JSONObject createStacStatisticsJson()
  {
    JSONObject json = new JSONObject();

    for (String asset : this.getAssetNames())
    {
      for (String band : BANDS)
      {
        JSONObject statistic = new JSONObject();
        statistic.put("min", BAND_MIN);
        statistic.put("max", BAND_MAX);
        statistic.put("mean", ( BAND_MIN + BAND_MAX ) / 2);
        statistic.put("count", 100);
        statistic.put("valid_percent", 100.0);

        json.put(asset + "_" + band, statistic);
      }
    }

    return json;
  }

  private String[] getAssetNames()
  {
    return this.assets == null ? new String[0] : this.assets.split(",");
  }

  private <T> T read(JSONObject json, Class<T> type)
  {
    try
    {
      return new ObjectMapper().readValue(json.toString(), type);
    }
    catch (JsonProcessingException e)
    {
      throw new ProgrammingErrorException(e);
    }
  }
}
