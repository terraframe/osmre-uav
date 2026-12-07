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
package gov.geoplatform.uasdm.facade;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.runwaysdk.dataaccess.ProgrammingErrorException;

import gov.geoplatform.uasdm.cog.TiTillerProxy.BBoxView;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ProductIF;
import gov.geoplatform.uasdm.model.StacItem;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.processing.StatusMonitorIF;
import gov.geoplatform.uasdm.remote.RemoteFileMetadata;
import gov.geoplatform.uasdm.remote.RemoteFileObject;
import gov.geoplatform.uasdm.remote.RemoteFileService;
import gov.geoplatform.uasdm.view.SiteObject;
import gov.geoplatform.uasdm.view.SiteObjectsResultSet;
import net.geoprism.spring.core.ApplicationContextHolder;

public class RemoteFileFacade
{
  /**
   * Static access to the RemoteFileService bean for callers which are not
   * managed by Spring. Spring beans should inject RemoteFileService directly
   * instead.
   */
  public static RemoteFileService getService()
  {
    return ApplicationContextHolder.getBean(RemoteFileService.class);
  }

  public static void download(String key, File destination) throws FileNotFoundException, IOException
  {
    getService().download(key, destination);
  }

  public static RemoteFileObject proxy(String url)
  {
    return getService().proxy(url);
  }

  public static String presignUrl(String key, Duration duration)
  {
    return getService().presignUrl(key, duration);
  }

  public static RemoteFileObject download(String key)
  {
    return getService().download(key);
  }

  public static RemoteFileObject download(String key, String range)
  {
    return getService().download(key, range);
  }

  public static void createFolder(String key)
  {
    getService().createFolder(key);
  }

  public static void copyObject(String sourceKey, String sourceBucket, String destKey, String destBucket)
  {
    getService().copyObject(sourceKey, sourceBucket, destKey, destBucket);
  }

  public static void copyFolder(String sourceKey, String sourceBucket, String destKey, String destBucket)
  {
    getService().copyFolder(sourceKey, sourceBucket, destKey, destBucket);
  }

  public static void deleteObject(String key)
  {
    getService().deleteObject(key);
  }

  public static void deleteObject(String key, String bucket)
  {
    getService().deleteObject(key, bucket);
  }

  public static void deleteObjects(String key)
  {
    getService().deleteObjects(key);
  }

  public static void deleteObjects(String key, String bucket)
  {
    getService().deleteObjects(key, bucket);
  }

  public static SiteObjectsResultSet getSiteObjects(UasComponentIF component, String folder, List<SiteObject> objects, Long pageNumber, Long pageSize)
  {
    return getService().getSiteObjects(component, folder, objects, pageNumber, pageSize);
  }

  public static void uploadFile(File child, String key, StatusMonitorIF monitor)
  {
    getService().uploadFile(child, key, monitor);
  }

  public static void uploadFile(String key, RemoteFileMetadata metadata, InputStream stream)
  {
    getService().putFile(key, metadata, stream);
  }

  public static Long calculateSize(UasComponentIF component)
  {
    return getService().calculateSize(component);
  }

  public static void uploadDirectory(File directory, String key, StatusMonitorIF monitor, boolean includeSubDirectories)
  {
    getService().uploadDirectory(directory, key, monitor, includeSubDirectories);
  }

  public static void uploadDirectory(File directory, String key, String bucket, StatusMonitorIF monitor, boolean includeSubDirectories)
  {
    getService().uploadDirectory(directory, key, bucket, monitor, includeSubDirectories);
  }

  public static boolean objectExists(String key)
  {
    return getService().objectExists(key);
  }

  public static Optional<String> findSuffix(String key, String suffix)
  {
    return getService().findSuffix(key, suffix);
  }

  public static void putStacItem(StacItem item)
  {
    getService().putStacItem(item);
  }

  public static void removeStacItem(ProductIF product)
  {
    getService().removeStacItem(product);
  }

  public static StacItem getStacItem(ProductIF product)
  {
    RemoteFileObject object = getService().getStacItem(product);

    if (object != null)
    {
      try (InputStream stream = object.getObjectContent())
      {
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(stream, StacItem.class);
      }
      catch (IOException e)
      {
        throw new ProgrammingErrorException(e);
      }
    }

    return null;
  }

  public static BBoxView getBoundingBox(Product product, DocumentIF mappable)
  {
    return getService().getBoundingBox(product, mappable);
  }

  public static String getUrl(String bucket, String key)
  {
    return getService().getUrl(bucket, key);
  }

  public static void destroy()
  {
    getService().destroy();
  }

}
