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
package gov.geoplatform.uasdm.bus;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.commons.lang.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

import com.runwaysdk.dataaccess.MdAttributeConcreteDAOIF;
import com.runwaysdk.dataaccess.MdBusinessDAOIF;
import com.runwaysdk.dataaccess.ProgrammingErrorException;
import com.runwaysdk.dataaccess.ValueObject;
import com.runwaysdk.dataaccess.database.Database;
import com.runwaysdk.dataaccess.metadata.MdBusinessDAO;
import com.runwaysdk.dataaccess.transaction.Transaction;
import com.runwaysdk.query.AttributeUUID;
import com.runwaysdk.query.Condition;
import com.runwaysdk.query.F;
import com.runwaysdk.query.MAX;
import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.OR;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.query.ValueQuery;
import com.runwaysdk.session.Session;

import gov.geoplatform.uasdm.CollectionStatus;
import gov.geoplatform.uasdm.Util;
import gov.geoplatform.uasdm.graph.Sensor;
import gov.geoplatform.uasdm.model.CollectionIF;
import gov.geoplatform.uasdm.model.ComponentFacade;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.ImageryWorkflowTaskIF;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.model.UasComponentIF;
import net.geoprism.GeoprismUser;
import net.geoprism.rbac.RoleConstants;

public class WorkflowTask extends WorkflowTaskBase implements ImageryWorkflowTaskIF
{
  private static final long  serialVersionUID = 1976980729;

  public static final String NEEDS_METADATA   = "NEEDS_METADATA";

  public WorkflowTask()
  {
    super();
  }

  @Override
  public void apply()
  {
    super.apply();

    CollectionStatus.updateStatus(this);
  }

  @Override
  @Transaction
  public void delete()
  {
    String component = this.getComponent();
    String product = this.getProductId();

    super.delete();

    CollectionStatus.updateStatus(component, product);
  }

  public static long getUserWorkflowTasksCount(String statuses)
  {
    WorkflowTaskQuery query = new WorkflowTaskQuery(new QueryFactory());

    if (isShowUserOnly())
    {
      query.WHERE(query.getGeoprismUser().EQ(GeoprismUser.getCurrentUser()));
    }

    if (statuses != null)
    {
      List<Condition> conditions = new LinkedList<Condition>();

      final JSONArray array = new JSONArray(statuses);

      for (int i = 0; i < array.length(); i++)
      {
        conditions.add(query.getStatus().EQ(array.getString(i)));
      }

      if (conditions.size() > 0)
      {
        query.AND(OR.get(conditions.toArray(new Condition[conditions.size()])));
      }
    }

    return query.getCount();
  }

  public static Page<WorkflowTask> getUserWorkflowTasks(String statuses, Integer pageNumber, Integer pageSize)
  {
    List<String> components = getUserWorkflowComponents(statuses, pageNumber, pageSize);
    Long count = getUserWorkflowComponentCount(statuses);

    if (components.size() > 0)
    {

      WorkflowTaskQuery query = new WorkflowTaskQuery(new QueryFactory());

      if (isShowUserOnly())
      {
        query.WHERE(query.getGeoprismUser().EQ(GeoprismUser.getCurrentUser()));
      }

      // if (statuses != null)
      // {
      // List<Condition> conditions = new LinkedList<Condition>();
      //
      // final JSONArray array = new JSONArray(statuses);
      //
      // for (int i = 0; i < array.length(); i++)
      // {
      // conditions.add(query.getStatus().EQ(array.getString(i)));
      // }
      //
      // if (conditions.size() > 0)
      // {
      // query.AND(OR.get(conditions.toArray(new
      // Condition[conditions.size()])));
      // }
      // }

      query.AND(query.getComponent().IN(components.toArray(new String[components.size()])));

      // query.ORDER_BY_ASC(query.getComponent());
      query.ORDER_BY_DESC(query.getCreateDate());
      // query.ORDER_BY_ASC(query.getLastUpdateDate());

      // if (pageNumber != null && pageSize != null)
      // {
      // query.restrictRows(pageSize, pageNumber);
      // }
      //
      // final long count = query.getCount();

      try (OIterator<? extends WorkflowTask> iterator = query.getIterator())
      {
        List<WorkflowTask> results = new LinkedList<WorkflowTask>(iterator.getAll());

        return new Page<WorkflowTask>(count, pageNumber, pageSize, results);
      }
    }

    return new Page<WorkflowTask>(count, pageNumber, pageSize, new LinkedList<>());
  }

  public static Long getUserWorkflowComponentCount(String statuses)
  {
    MdBusinessDAOIF mdAbstractWorkflow = MdBusinessDAO.getMdBusinessDAO(AbstractWorkflowTask.CLASS);
    MdBusinessDAOIF mdWorkflow = MdBusinessDAO.getMdBusinessDAO(WorkflowTask.CLASS);
    MdAttributeConcreteDAOIF componentAttribute = mdWorkflow.definesAttribute(WorkflowTask.COMPONENT);
    MdAttributeConcreteDAOIF userAttribute = mdAbstractWorkflow.definesAttribute(AbstractWorkflowTask.GEOPRISMUSER);
    MdAttributeConcreteDAOIF statusAttribute = mdAbstractWorkflow.definesAttribute(AbstractWorkflowTask.STATUS);

    // Runway doesn't support doing a count distinct query so I am circumventing
    // the ORM api and doing a direct query
    StringBuilder builder = new StringBuilder();
    builder.append("SELECT count (DISTINCT workflow_task_2." + componentAttribute.getColumnName() + ") AS component_3\n");
    builder.append("FROM " + mdAbstractWorkflow.getTableName() + " abstract_workflow_task_4,\n");
    builder.append("     " + mdWorkflow.getTableName() + " workflow_task_2 \n");
    builder.append("WHERE workflow_task_2.oid = abstract_workflow_task_4.oid\n");

    if (isShowUserOnly())
    {
      builder.append("AND abstract_workflow_task_4." + userAttribute.getColumnName() + " = '" + GeoprismUser.getCurrentUser().getOid() + "' ");
    }

    if (statuses != null)
    {
      final JSONArray array = new JSONArray(statuses);

      if (array.length() > 0)
      {
        builder.append("AND (");

        for (int i = 0; i < array.length(); i++)
        {
          if (i != 0)
          {
            builder.append(" OR");
          }
          builder.append(" abstract_workflow_task_4." + statusAttribute.getColumnName() + " = '" + array.getString(i) + "'");
        }

        builder.append(") \n");
      }
    }

    try (ResultSet rs = Database.query(builder.toString()))
    {
      if (rs.next())
      {
        long count = rs.getLong(1);

        return count;
      }

      return 0L;
    }
    catch (SQLException e)
    {
      throw new ProgrammingErrorException(e);
    }
  }

  public JSONObject toJSON()
  {
    ImageryComponent component = this.getImageryComponent();

    final List<UasComponentIF> ancestors = component.getAncestors();
    Collections.reverse(ancestors);

    final JSONArray parents = new JSONArray();

    for (UasComponentIF ancestor : ancestors)
    {
      parents.put(ancestor.getName());
    }

    JSONObject obj = super.toJSON();
    obj.put("uploadId", this.getUploadId());
    obj.put("uploadTarget", this.getUploadTarget());
    obj.put("collection", component.getOid());
    obj.put("collectionLabel", component.getName());
    obj.put("message", this.getMessage());
    obj.put("status", this.getNormalizedStatus());
    obj.put("lastUpdateDate", Util.formatIso8601(this.getLastUpdateDate(), true));
    obj.put("createDate", Util.formatIso8601(this.getCreateDate(), true));
    obj.put("type", this.getType());
    obj.put("ancestors", parents);

    if (component instanceof CollectionIF)
    {
      ( (CollectionIF) component ).getMetadata().ifPresent(metadata -> {
        Sensor sensor = metadata.getSensor();

        if (sensor != null)
        {
          obj.put("sensorName", sensor.getName());
        }
      });
    }

    return obj;
  }

  /**
   * Returns a label of a component associated with this task.
   * 
   * @return label of a component associated with this task.
   */
  public String getComponentLabel()
  {
    return this.getImageryComponent().getName();
  }

  @Override
  public String getDetailedComponentLabel()
  {
    UasComponentIF component = this.getComponentInstance();

    List<UasComponentIF> components = component.getAncestors();
    Collections.reverse(components);
    components.add(component);

    String label = StringUtils.join(components.stream().map(a -> a.getName()).collect(Collectors.toList()), ", ");

    return label;
  }

  public ImageryComponent getImageryComponent()
  {
    return (ImageryComponent) getComponentInstance();
  }

  public UasComponentIF getComponentInstance()
  {
    return gov.geoplatform.uasdm.graph.UasComponent.get(this.getComponent());
  }

  public static boolean isShowUserOnly()
  {
    return Session.getCurrentSession() == null || !Session.getCurrentSession().userHasRole(RoleConstants.ADMIN);
  }

  public static List<String> getUserWorkflowComponents(String statuses, Integer pageNumber, Integer pageSize)
  {
    ValueQuery vQuery = new ValueQuery(new QueryFactory());
    WorkflowTaskQuery query = new WorkflowTaskQuery(vQuery);

    MAX max = F.MAX(query.getCreateDate());

    vQuery.SELECT(query.getComponent(COMPONENT), max);

    if (isShowUserOnly())
    {
      vQuery.WHERE(query.getGeoprismUser().EQ(GeoprismUser.getCurrentUser()));
    }

    if (statuses != null)
    {
      List<Condition> conditions = new LinkedList<Condition>();

      final JSONArray array = new JSONArray(statuses);

      for (int i = 0; i < array.length(); i++)
      {
        conditions.add(query.getStatus().EQ(array.getString(i)));
      }

      if (conditions.size() > 0)
      {
        vQuery.AND(OR.get(conditions.toArray(new Condition[conditions.size()])));
      }
    }

    vQuery.GROUP_BY((AttributeUUID) query.getComponent(COMPONENT));

    vQuery.ORDER_BY_DESC(max);

    if (pageNumber != null && pageSize != null)
    {
      vQuery.restrictRows(pageSize, pageNumber);
    }

    List<String> components = new LinkedList<String>();

    // The paging, if any, is already applied by restrictRows above
    try (OIterator<ValueObject> iterator = vQuery.getIterator())
    {
      while (iterator.hasNext())
      {
        ValueObject vObject = iterator.next();
        String component = vObject.getValue(COMPONENT);

        components.add(component);
      }
    }

    return components;
  }

  public static JSONArray getComponentTasks(String componentId, String productId)
  {
    List<? extends WorkflowTask> tasks;

    boolean isCollection = StringUtils.isBlank(productId);
    if (StringUtils.isNotBlank(componentId))
    {
      UasComponentIF c = ComponentFacade.getComponent(componentId);

      isCollection = ( c instanceof CollectionIF );
    }

    if (isCollection)
    {
      tasks = getTasksForComponent(componentId);
    }
    else
    {
      tasks = getTasksForProduct(productId);
    }

    JSONArray results = new JSONArray();

    for (WorkflowTask task : tasks)
    {
      results.put(task.toJSON());
    }

    return results;
  }

  public static List<? extends WorkflowTask> getTasksForComponent(String componentId)
  {
    WorkflowTaskQuery query = new WorkflowTaskQuery(new QueryFactory());
    query.WHERE(query.getComponent().EQ(componentId));
    query.ORDER_BY_DESC(query.getCreateDate());

    try (OIterator<? extends WorkflowTask> iterator = query.getIterator())
    {
      return iterator.getAll();
    }
  }

  public static List<? extends WorkflowTask> getTasksForProduct(String productId)
  {
    WorkflowTaskQuery query = new WorkflowTaskQuery(new QueryFactory());
    query.WHERE(query.getProductId().EQ(productId));
    query.ORDER_BY_DESC(query.getCreateDate());

    try (OIterator<? extends WorkflowTask> iterator = query.getIterator())
    {
      return iterator.getAll();
    }
  }

}
