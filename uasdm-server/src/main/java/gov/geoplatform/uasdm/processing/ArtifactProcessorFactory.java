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
package gov.geoplatform.uasdm.processing;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import com.runwaysdk.resource.ApplicationFileResource;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.model.UasComponentIF;

/**
 * Creates the validators and processors used to process uploaded artifacts
 * (orthophotos, DEMs and point clouds). Most of them run GDAL or other command
 * line tools, so this is the place to replace them in tests.
 *
 * @see gov.geoplatform.uasdm.bus.OrthoProcessingTask
 */
@Component
public class ArtifactProcessorFactory
{
  /**
   * @return True if the resource is an archive holding a tif and its
   *         .aux.xml georeference file
   */
  public boolean isGeoreferencedArchive(ApplicationFileResource resource)
  {
    return new GeoreferenceValidator().isValid(resource);
  }

  /**
   * @return True if the resource is already a cloud optimized geotiff
   */
  public boolean isValidCog(ApplicationFileResource resource)
  {
    return new CogTifValidator().isValidCog(resource);
  }

  /**
   * @return True if a PotreeConverter executable is configured
   */
  public boolean isPotreeEnabled()
  {
    return !StringUtils.isEmpty(AppProperties.getPotreeConverterPath());
  }

  /**
   * Applies the georeference file in an archive to its tif.
   */
  public S3FileUpload georeferenceArchive(String s3Path, Product product, UasComponentIF component, StatusMonitorIF monitor)
  {
    return new GeoreferenceArchiveProcessor(s3Path, product, component, monitor);
  }

  /**
   * Converts a tif to a cloud optimized geotiff.
   */
  public S3FileUpload cogTif(String s3Path, Product product, UasComponentIF component, StatusMonitorIF monitor)
  {
    return new CogTifProcessor(s3Path, product, component, monitor);
  }

  /**
   * Generates a PNG preview of a tif.
   */
  public S3FileUpload png(String s3Path, Product product, UasComponentIF component, StatusMonitorIF monitor)
  {
    return new GdalPNGGenerator(s3Path, product, component, monitor);
  }

  /**
   * Generates a hillshade of a DEM.
   */
  public S3FileUpload hillshade(String s3Path, Product product, UasComponentIF component, StatusMonitorIF monitor)
  {
    return new HillshadeProcessor(s3Path, product, component, monitor);
  }

  /**
   * Converts a point cloud to the Potree format.
   */
  public Processor potreeConverter(String s3Path, Product product, UasComponentIF component, StatusMonitorIF monitor)
  {
    return new PotreeConverterProcessor(s3Path, product, component, monitor);
  }
}
