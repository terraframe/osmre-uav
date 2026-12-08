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
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import com.runwaysdk.business.graph.VertexObject;

import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.model.ProductIF;
import gov.geoplatform.uasdm.model.StacItem;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.service.business.IndexService;
import gov.geoplatform.uasdm.view.QueryResult;
import net.geoprism.graph.LabeledPropertyGraphSynchronization;
import net.geoprism.graph.LabeledPropertyGraphTypeVersion;
import net.geoprism.spring.core.ApplicationContextHolder;

public class IndexFacade
{
  /**
   * Static access to the IndexService bean for callers which are not managed by
   * Spring. Spring beans should inject IndexService directly instead.
   */
  public static IndexService getIndex()
  {
    return ApplicationContextHolder.getBean(IndexService.class);
  }

  public static boolean startup()
  {
    return getIndex().startup();
  }

  public static void shutdown()
  {
    getIndex().shutdown();
  }

  public static void clear()
  {
    getIndex().clear();
  }

  public static void deleteDocuments(String fieldId, String oid)
  {
    getIndex().deleteDocuments(fieldId, oid);
  }

  public static void deleteDocument(UasComponentIF component, String key)
  {
    getIndex().deleteDocument(component, key);
  }

  public static void updateOrCreateDocument(List<UasComponentIF> ancestors, UasComponentIF component, String key, String name)
  {
    getIndex().updateOrCreateDocument(ancestors, component, key, name);
  }

  public static void updateOrCreateMetadataDocument(List<UasComponentIF> ancestors, UasComponentIF component, String key, String name, File metadata)
  {
    getIndex().updateOrCreateMetadataDocument(ancestors, component, key, name, metadata);
  }

  public static void updateComponent(UasComponentIF component, boolean isNameModified)
  {
    getIndex().updateComponent(component, isNameModified);
  }

  public static void createDocument(List<UasComponentIF> ancestors, UasComponentIF component)
  {
    getIndex().createDocument(ancestors, component);
  }

  public static List<QueryResult> query(String text)
  {
    return getIndex().query(text);
  }

  public static void createStacItems(ProductIF product)
  {
    getIndex().createStacItems(product);
  }

  public static void removeStacItems(ProductIF product)
  {
    getIndex().removeStacItems(product);
  }

  public static JSONArray getTotals(String text, JSONArray filters)
  {
    return getIndex().getTotals(text, filters);
  }

  public static Page<StacItem> getItems(JSONObject criteria, Integer pageSize, Integer pageNumber)
  {
    return getIndex().getItems(criteria, pageSize, pageNumber);
  }

  public static void createDocument(LabeledPropertyGraphSynchronization synchronization, VertexObject object)
  {
    getIndex().createDocument(synchronization, object);
  }

  public static void deleteDocuments(LabeledPropertyGraphSynchronization synchronization)
  {
    getIndex().deleteDocuments(synchronization);
  }

  public static void deleteDocuments(LabeledPropertyGraphTypeVersion version)
  {
    getIndex().deleteDocuments(version);
  }

  public static void deleteStacIndex()
  {
    getIndex().deleteStacIndex();
  }
}
