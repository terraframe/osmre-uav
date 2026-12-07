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
import java.util.LinkedList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import com.runwaysdk.business.graph.VertexObject;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.model.ProductIF;
import gov.geoplatform.uasdm.model.StacItem;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.service.IndexService;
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
    if (AppProperties.isSearchEnabled())
    {
      return getIndex().startup();
    }

    return true;
  }

  public static void shutdown()
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().shutdown();
    }
  }

  public static void clear()
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().clear();
    }
  }

  public static void deleteDocuments(String fieldId, String oid)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().deleteDocuments(fieldId, oid);
    }
  }

  public static void deleteDocument(UasComponentIF component, String key)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().deleteDocument(component, key);
    }
  }

  public static void updateOrCreateDocument(List<UasComponentIF> ancestors, UasComponentIF component, String key, String name)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().updateOrCreateDocument(ancestors, component, key, name);
    }
  }

  public static void updateOrCreateMetadataDocument(List<UasComponentIF> ancestors, UasComponentIF component, String key, String name, File metadata)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().updateOrCreateMetadataDocument(ancestors, component, key, name, metadata);
    }
  }

  public static void updateComponent(UasComponentIF component, boolean isNameModified)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().updateComponent(component, isNameModified);
    }
  }

  public static void createDocument(List<UasComponentIF> ancestors, UasComponentIF component)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().createDocument(ancestors, component);
    }
  }

  public static List<QueryResult> query(String text)
  {
    if (AppProperties.isSearchEnabled())
    {
      return getIndex().query(text);
    }

    return new LinkedList<QueryResult>();
  }

  public static void createStacItems(ProductIF product)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().createStacItems(product);
    }
  }

  public static void removeStacItems(ProductIF product)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().removeStacItems(product);
    }
  }

  public static JSONArray getTotals(String text, JSONArray filters)
  {
    if (AppProperties.isSearchEnabled())
    {
      return getIndex().getTotals(text, filters);
    }

    return new JSONArray();
  }

  public static Page<StacItem> getItems(JSONObject criteria, Integer pageSize, Integer pageNumber)
  {
    if (AppProperties.isSearchEnabled())
    {
      return getIndex().getItems(criteria, pageSize, pageNumber);
    }

    return new Page<StacItem>();
  }

  public static void createDocument(LabeledPropertyGraphSynchronization synchronization, VertexObject object)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().createDocument(synchronization, object);
    }
  }

  public static void deleteDocuments(LabeledPropertyGraphSynchronization synchronization)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().deleteDocuments(synchronization);
    }
  }

  public static void deleteDocuments(LabeledPropertyGraphTypeVersion version)
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().deleteDocuments(version);
    }
  }

  public static void deleteStacIndex()
  {
    if (AppProperties.isSearchEnabled())
    {
      getIndex().deleteStacIndex();
    }
  }
}
