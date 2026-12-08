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

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.util.MultiValueMap;

import com.runwaysdk.dataaccess.ProgrammingErrorException;

import gov.geoplatform.uasdm.cog.CogPreviewParams;
import gov.geoplatform.uasdm.cog.TiTillerProxy;
import gov.geoplatform.uasdm.cog.model.TitilerCogInfo;
import gov.geoplatform.uasdm.cog.model.TitilerCogStatistics;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ProductIF;

/**
 * TiTiler proxy for tests which never contacts a TiTiler server. Every call
 * returns a fixed response.
 */
public class MockTiTillerProxy extends TiTillerProxy
{
  /**
   * Bounding box returned by {@link #getBoundingBox(ProductIF, DocumentIF)} and
   * used as the bounds in the COG info and tilejson.
   */
  public static final BBoxView BOUNDING_BOX = new BBoxView(-111.12441929215683, 39.32065294027042, -111.12343879151011, 39.32106566894064);

  /**
   * Statistics for a single band, in the format TiTiler returns from
   * /cog/statistics.
   */
  public static final String   STATISTICS   = "{\"b1\": {\"min\": 0.0, \"max\": 255.0, \"mean\": 127.5, \"count\": 100, \"sum\": 12750.0, \"std\": 73.9, \"median\": 128.0, \"majority\": 0.0, \"minority\": 255.0, \"unique\": 256, \"histogram\": [[10, 10], [0.0, 127.5, 255.0]], \"valid_percent\": 100.0, \"masked_pixels\": 0, \"valid_pixels\": 100, \"percentile_2\": 5.0, \"percentile_98\": 250.0}}";

  @Override
  public TitilerCogStatistics getCogStatistics(DocumentIF document)
  {
    return new TitilerCogStatistics(STATISTICS);
  }

  @Override
  public TitilerCogStatistics getCogStatistics(String url)
  {
    return new TitilerCogStatistics(STATISTICS);
  }

  @Override
  public TitilerCogInfo getCogInfo(DocumentIF document)
  {
    return this.createCogInfo();
  }

  @Override
  public TitilerCogInfo getCogInfo(String url)
  {
    return this.createCogInfo();
  }

  /**
   * Returns a 1x1 PNG.
   */
  @Override
  public InputStream getCogPreview(ProductIF product, DocumentIF document, CogPreviewParams params)
  {
    return createPng();
  }

  @Override
  public BBoxView getBoundingBox(ProductIF product, DocumentIF document)
  {
    return BOUNDING_BOX;
  }

  /**
   * Returns a 1x1 PNG.
   */
  @Override
  public InputStream tiles(String path, String matrixSetId, String x, String y, String z, String scale, String format, MultiValueMap<String, String> queryParams)
  {
    return createPng();
  }

  /**
   * Returns a minimal tilejson document. Unlike the real proxy, it does not
   * update the collection's download count.
   */
  @Override
  public JSONObject tilejson(DocumentIF document, String contextPath, boolean isPublished)
  {
    JSONObject json = new JSONObject();
    json.put("tilejson", "2.2.0");
    json.put("version", "1.0.0");
    json.put("scheme", "xyz");
    json.put("tiles", new JSONArray().put(contextPath + "/api/cog/tiles/WebMercatorQuad/{z}/{x}/{y}"));
    json.put("minzoom", 0);
    json.put("maxzoom", 24);
    json.put("bounds", BOUNDING_BOX.toJSON());

    return json;
  }

  /**
   * Returns an empty response.
   */
  @Override
  public InputStream authenticatedInvokeURL(URI endpoint, String resourcePath, Map<String, List<String>> parameters)
  {
    return new ByteArrayInputStream(new byte[0]);
  }

  private TitilerCogInfo createCogInfo()
  {
    TitilerCogInfo info = new TitilerCogInfo();
    info.setBounds(Arrays.asList(BOUNDING_BOX.getMinLong(), BOUNDING_BOX.getMinLat(), BOUNDING_BOX.getMaxLong(), BOUNDING_BOX.getMaxLat()));
    info.setMinzoom(0);
    info.setMaxzoom(24);
    info.setDtype("uint8");
    info.setCount(1);
    info.setWidth(1);
    info.setHeight(1);

    return info;
  }

  /**
   * Creates a 1x1 PNG.
   */
  public static InputStream createPng()
  {
    try (ByteArrayOutputStream out = new ByteArrayOutputStream())
    {
      ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), "png", out);

      return new ByteArrayInputStream(out.toByteArray());
    }
    catch (IOException e)
    {
      throw new ProgrammingErrorException(e);
    }
  }
}
