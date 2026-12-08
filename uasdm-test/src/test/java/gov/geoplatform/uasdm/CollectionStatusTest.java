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
package gov.geoplatform.uasdm;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.OR;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;
import com.runwaysdk.system.SingleActor;

import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.OrthoProcessingTask;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.test.Area51DataSet;
import net.geoprism.GeoprismUser;

/**
 * Saving or deleting a {@link WorkflowTask} calls
 * {@link CollectionStatus#updateStatus(String, String)}, so the statuses these
 * tests look at are often created as a side effect of saving a task. Deleting
 * the tasks does not delete the statuses, so the tear down removes them.
 */
public class CollectionStatusTest extends Area51DataTest
{
  private String collectionOid;

  private String missionOid;

  private String productOid;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    this.collectionOid = Area51DataSet.COLLECTION_FISHBED.getServerObject().getOid();
    this.missionOid = Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject().getOid();
    this.productOid = Area51DataSet.PRODUCT.getServerObject().getOid();

    deleteStatuses();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    // Deleting the tasks updates the statuses, so delete them afterwards
    super.tearDown();

    deleteStatuses();
  }

  private void deleteStatuses()
  {
    CollectionStatusQuery query = new CollectionStatusQuery(new QueryFactory());
    query.WHERE(OR.get(query.getComponent().EQ(this.collectionOid), query.getComponent().EQ(this.missionOid), query.getProductId().EQ(this.productOid)));

    try (OIterator<? extends CollectionStatus> it = query.getIterator())
    {
      for (CollectionStatus status : it.getAll())
      {
        status.delete();
      }
    }
  }

  private static List<CollectionStatus> getStatusesForComponent(String componentId)
  {
    CollectionStatusQuery query = new CollectionStatusQuery(new QueryFactory());
    query.WHERE(query.getComponent().EQ(componentId));

    try (OIterator<? extends CollectionStatus> it = query.getIterator())
    {
      return new LinkedList<CollectionStatus>(it.getAll());
    }
  }

  private static CollectionStatus getStatusForComponent(String componentId)
  {
    List<CollectionStatus> statuses = getStatusesForComponent(componentId);

    Assert.assertEquals(1, statuses.size());

    return statuses.get(0);
  }

  /**
   * A task which is not saved, for the status logic which does not need the
   * database.
   */
  private static WorkflowTask newTask(String status)
  {
    WorkflowTask task = new WorkflowTask();
    task.setStatus(status);

    return task;
  }

  /**
   * The logged in user, or the test admin if the session user is not a
   * GeoprismUser
   */
  private static GeoprismUser getSessionUser()
  {
    SingleActor actor = GeoprismUser.getCurrentUser();

    if (actor instanceof GeoprismUser)
    {
      return (GeoprismUser) actor;
    }

    return Area51DataSet.USER_ADMIN.getServerObject();
  }

  private static WorkflowAction newAction(TaskActionType type)
  {
    WorkflowAction action = new WorkflowAction();
    action.setActionType(type.getType());

    return action;
  }

  private <T extends WorkflowTask> T createTask(T task, String componentId, String productId, String status)
  {
    return createTask(task, Area51DataSet.USER_ADMIN.getServerObject(), componentId, productId, status);
  }

  private <T extends WorkflowTask> T createTask(T task, GeoprismUser user, String componentId, String productId, String status)
  {
    task.setGeoprismUser(user);
    task.setComponent(componentId);
    task.setProductId(productId);
    task.setUploadId("collection-status-test-" + UUID.randomUUID());
    task.setTaskLabel("Collection status test");
    task.setStatus(status);
    task.apply();

    return task;
  }

  private WorkflowTask createTask(String status)
  {
    return createTask(new WorkflowTask(), this.collectionOid, null, status);
  }

  private static void addAction(WorkflowTask task, TaskActionType type)
  {
    WorkflowAction action = new WorkflowAction();
    action.setActionType(type.getType());
    action.setDescription("Collection status test action");
    action.setWorkflowTask(task);
    action.apply();
  }

  private static Map<String, LinkedList<WorkflowTask>> groups(WorkflowTask... firstTasks)
  {
    Map<String, LinkedList<WorkflowTask>> groups = new HashMap<String, LinkedList<WorkflowTask>>();

    for (int i = 0; i < firstTasks.length; i++)
    {
      groups.put("group" + i, new LinkedList<WorkflowTask>(Collections.singletonList(firstTasks[i])));
    }

    return groups;
  }

  /*
   * getStatus
   */

  @Test
  @Request
  public void testGetStatusFailed()
  {
    Assert.assertEquals("Failed", CollectionStatus.getStatus(newTask(WorkflowTaskStatus.ERROR.toString())));
    Assert.assertEquals("Failed", CollectionStatus.getStatus(newTask(ODMStatus.FAILED.getLabel())));
  }

  @Test
  @Request
  public void testGetStatusProcessing()
  {
    String[] statuses = new String[] { //
        WorkflowTaskStatus.QUEUED.toString(), //
        WorkflowTaskStatus.PROCESSING.toString(), //
        WorkflowTaskStatus.UPLOADING.toString(), //
        WorkflowTaskStatus.STARTED.toString(), //
        ODMStatus.RUNNING.getLabel(), //
        "Pending" };

    for (String status : statuses)
    {
      Assert.assertEquals("Status [" + status + "]", "Processing", CollectionStatus.getStatus(newTask(status)));
    }
  }

  @Test
  @Request
  public void testGetStatusCompleteWithoutActions()
  {
    Assert.assertEquals("Complete", CollectionStatus.getStatus(newTask(WorkflowTaskStatus.COMPLETE.toString())));
  }

  @Test
  @Request
  public void testGetStatusCompleteWithInfoAction()
  {
    WorkflowTask task = createTask(WorkflowTaskStatus.COMPLETE.toString());
    addAction(task, TaskActionType.INFO);

    Assert.assertEquals("Complete", CollectionStatus.getStatus(task));
  }

  @Test
  @Request
  public void testGetStatusCompleteWithWarningAction()
  {
    WorkflowTask task = createTask(WorkflowTaskStatus.COMPLETE.toString());
    addAction(task, TaskActionType.INFO);
    addAction(task, TaskActionType.WARNING);

    Assert.assertEquals("Warning", CollectionStatus.getStatus(task));
  }

  @Test
  @Request
  public void testGetStatusCompleteWithErrorAction()
  {
    WorkflowTask task = createTask(WorkflowTaskStatus.COMPLETE.toString());
    addAction(task, TaskActionType.ERROR);

    // An error action on a task which finished is only a warning
    Assert.assertEquals("Warning", CollectionStatus.getStatus(task));
  }

  @Test
  @Request
  public void testGetStatusFailedIgnoresActions()
  {
    WorkflowTask task = createTask(WorkflowTaskStatus.ERROR.toString());
    addAction(task, TaskActionType.WARNING);

    Assert.assertEquals("Failed", CollectionStatus.getStatus(task));
  }

  /*
   * mergeTaskActionStatuses
   */

  @Test
  @Request
  public void testMergeTaskActionStatusesEmpty()
  {
    Assert.assertEquals(TaskActionType.INFO.getType(), CollectionStatus.mergeTaskActionStatuses(new LinkedList<WorkflowAction>()));
  }

  @Test
  @Request
  public void testMergeTaskActionStatusesInfo()
  {
    List<WorkflowAction> actions = Arrays.asList(newAction(TaskActionType.INFO), newAction(TaskActionType.INFO));

    Assert.assertEquals(TaskActionType.INFO.getType(), CollectionStatus.mergeTaskActionStatuses(actions));
  }

  @Test
  @Request
  public void testMergeTaskActionStatusesWarning()
  {
    List<WorkflowAction> actions = Arrays.asList(newAction(TaskActionType.INFO), newAction(TaskActionType.WARNING), newAction(TaskActionType.INFO));

    Assert.assertEquals(TaskActionType.WARNING.getType(), CollectionStatus.mergeTaskActionStatuses(actions));
  }

  @Test
  @Request
  public void testMergeTaskActionStatusesError()
  {
    // The error wins wherever it is in the list
    List<WorkflowAction> actions = Arrays.asList(newAction(TaskActionType.ERROR), newAction(TaskActionType.WARNING), newAction(TaskActionType.INFO));

    Assert.assertEquals(TaskActionType.ERROR.getType(), CollectionStatus.mergeTaskActionStatuses(actions));
  }

  /*
   * mergeTaskGroupStatuses
   */

  @Test
  @Request
  public void testMergeTaskGroupStatusesEmpty()
  {
    Assert.assertEquals("Complete", CollectionStatus.mergeTaskGroupStatuses(new HashMap<String, LinkedList<WorkflowTask>>()));
  }

  @Test
  @Request
  public void testMergeTaskGroupStatusesComplete()
  {
    String complete = WorkflowTaskStatus.COMPLETE.toString();

    Assert.assertEquals("Complete", CollectionStatus.mergeTaskGroupStatuses(groups(newTask(complete), newTask(complete))));
  }

  @Test
  @Request
  public void testMergeTaskGroupStatusesFailedOverComplete()
  {
    Map<String, LinkedList<WorkflowTask>> groups = groups(newTask(WorkflowTaskStatus.COMPLETE.toString()), newTask(WorkflowTaskStatus.ERROR.toString()));

    Assert.assertEquals("Failed", CollectionStatus.mergeTaskGroupStatuses(groups));
  }

  @Test
  @Request
  public void testMergeTaskGroupStatusesProcessingOverFailed()
  {
    Map<String, LinkedList<WorkflowTask>> groups = groups(newTask(WorkflowTaskStatus.ERROR.toString()), newTask(ODMStatus.RUNNING.getLabel()), newTask(WorkflowTaskStatus.COMPLETE.toString()));

    Assert.assertEquals("Processing", CollectionStatus.mergeTaskGroupStatuses(groups));
  }

  @Test
  @Request
  public void testMergeTaskGroupStatusesWarningOverComplete()
  {
    WorkflowTask warning = createTask(WorkflowTaskStatus.COMPLETE.toString());
    addAction(warning, TaskActionType.WARNING);

    Map<String, LinkedList<WorkflowTask>> groups = groups(newTask(WorkflowTaskStatus.COMPLETE.toString()), warning);

    Assert.assertEquals("Warning", CollectionStatus.mergeTaskGroupStatuses(groups));
  }

  @Test
  @Request
  public void testMergeTaskGroupStatusesUsesFirstTaskOfGroup()
  {
    // Only the first (most recent) task of each group counts
    LinkedList<WorkflowTask> tasks = new LinkedList<WorkflowTask>();
    tasks.add(newTask(WorkflowTaskStatus.COMPLETE.toString()));
    tasks.add(newTask(WorkflowTaskStatus.ERROR.toString()));

    Map<String, LinkedList<WorkflowTask>> groups = new HashMap<String, LinkedList<WorkflowTask>>();
    groups.put("group", tasks);

    Assert.assertEquals("Complete", CollectionStatus.mergeTaskGroupStatuses(groups));
  }

  /*
   * createTaskGroups
   */

  @Test
  @Request
  public void testCreateTaskGroups()
  {
    WorkflowTask task1 = newTask(WorkflowTaskStatus.COMPLETE.toString());
    OrthoProcessingTask task2 = new OrthoProcessingTask();
    WorkflowTask task3 = newTask(WorkflowTaskStatus.ERROR.toString());

    Map<String, LinkedList<WorkflowTask>> groups = CollectionStatus.createTaskGroups(Arrays.asList(task1, task2, task3));

    Assert.assertEquals(2, groups.size());
    Assert.assertEquals(Arrays.asList(task1, task3), groups.get(WorkflowTask.CLASS));
    Assert.assertEquals(Arrays.asList(task2), groups.get(OrthoProcessingTask.CLASS));
  }

  @Test
  @Request
  public void testCreateTaskGroupsEmpty()
  {
    Assert.assertTrue(CollectionStatus.createTaskGroups(new LinkedList<WorkflowTask>()).isEmpty());
  }

  /*
   * updateStatus
   */

  @Test
  @Request
  public void testUpdateStatusBlankComponent()
  {
    Assert.assertEquals(0, CollectionStatus.updateStatus(null, null));
    Assert.assertEquals(0, CollectionStatus.updateStatus("", null));
  }

  @Test
  @Request
  public void testUpdateStatusWithoutTasks()
  {
    Assert.assertEquals(0, CollectionStatus.updateStatus(this.collectionOid, null));
    Assert.assertEquals(0, getStatusesForComponent(this.collectionOid).size());
  }

  @Test
  @Request
  public void testUpdateStatusCreatesStatus()
  {
    // Saving the task updates the status
    createTask(ODMStatus.RUNNING.getLabel());

    CollectionStatus status = getStatusForComponent(this.collectionOid);

    Assert.assertEquals("Processing", status.getStatus());
    Assert.assertNotNull(status.getLastModificationDate());
  }

  @Test
  @Request
  public void testUpdateStatusUpdatesExistingStatus()
  {
    WorkflowTask task = createTask(ODMStatus.RUNNING.getLabel());

    String oid = getStatusForComponent(this.collectionOid).getOid();

    task.lock();
    task.setStatus(WorkflowTaskStatus.ERROR.toString());
    task.apply();

    CollectionStatus status = getStatusForComponent(this.collectionOid);

    Assert.assertEquals(oid, status.getOid());
    Assert.assertEquals("Failed", status.getStatus());

    // Calling it directly updates the same status again
    Assert.assertEquals(1, CollectionStatus.updateStatus(this.collectionOid, null));
    Assert.assertEquals(oid, getStatusForComponent(this.collectionOid).getOid());
  }

  @Test
  @Request
  public void testUpdateStatusMergesTaskTypes()
  {
    createTask(WorkflowTaskStatus.COMPLETE.toString());
    createTask(new OrthoProcessingTask(), this.collectionOid, null, WorkflowTaskStatus.ERROR.toString());

    Assert.assertEquals("Failed", getStatusForComponent(this.collectionOid).getStatus());
  }

  @Test
  @Request
  public void testUpdateStatusSetsProduct()
  {
    createTask(new WorkflowTask(), this.collectionOid, this.productOid, WorkflowTaskStatus.COMPLETE.toString());

    CollectionStatus status = getStatusForComponent(this.collectionOid);

    Assert.assertEquals("Complete", status.getStatus());
    Assert.assertEquals(this.productOid, status.getProductId());
  }

  @Test
  @Request
  public void testUpdateStatusNonCollectionWithoutProduct()
  {
    createTask(new WorkflowTask(), this.missionOid, null, WorkflowTaskStatus.COMPLETE.toString());

    // Only collections and products have a status
    Assert.assertEquals(0, CollectionStatus.updateStatus(this.missionOid, null));
    Assert.assertEquals(0, getStatusesForComponent(this.missionOid).size());
  }

  @Test
  @Request
  public void testUpdateStatusNonCollectionWithProduct()
  {
    createTask(new WorkflowTask(), this.missionOid, this.productOid, ODMStatus.RUNNING.getLabel());

    CollectionStatus status = getStatusForComponent(this.missionOid);

    Assert.assertEquals("Processing", status.getStatus());
    Assert.assertEquals(this.productOid, status.getProductId());
  }

  @Test
  @Request
  public void testUpdateStatusFromTask()
  {
    WorkflowTask task = createTask(WorkflowTaskStatus.COMPLETE.toString());

    deleteStatuses();

    CollectionStatus.updateStatus(task);

    Assert.assertEquals("Complete", getStatusForComponent(this.collectionOid).getStatus());
  }

  /*
   * toJSON
   */

  @Test
  @Request
  public void testToJSON()
  {
    createTask(WorkflowTaskStatus.COMPLETE.toString());

    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    CollectionStatus status = getStatusForComponent(this.collectionOid);

    JSONObject json = status.toJSON();

    Assert.assertEquals(collection.getName(), json.getString("label"));
    Assert.assertEquals(collection.getOid(), json.getString("collectionId"));
    Assert.assertEquals(collection.getOid(), json.getString("componentId"));
    Assert.assertEquals(Collection.class.getSimpleName(), json.getString("componentType"));
    Assert.assertEquals("Complete", json.getString("status"));
    Assert.assertTrue(json.has("lastUpdateDate"));
    Assert.assertFalse(json.has("productId"));
    Assert.assertFalse(json.has("productName"));

    // Ancestors are listed from the top down
    JSONArray ancestors = json.getJSONArray("ancestors");

    Assert.assertEquals(3, ancestors.length());
    Assert.assertEquals(Area51DataSet.SITE_AREA_51.getName(), ancestors.getString(0));
    Assert.assertEquals(Area51DataSet.PROJECT_DREAMLAND.getName(), ancestors.getString(1));
    Assert.assertEquals(Area51DataSet.MISSION_HAVE_DOUGHNUT.getName(), ancestors.getString(2));
  }

  @Test
  @Request
  public void testToJSONWithProduct()
  {
    createTask(new WorkflowTask(), this.collectionOid, this.productOid, WorkflowTaskStatus.COMPLETE.toString());

    Product product = Area51DataSet.PRODUCT.getServerObject();

    JSONObject json = getStatusForComponent(this.collectionOid).toJSON();

    Assert.assertEquals(product.getOid(), json.getString("productId"));
    Assert.assertEquals(product.getProductName(), json.getString("productName"));
  }

  @Test
  @Request
  public void testToJSONWithInvalidProduct()
  {
    CollectionStatus status = new CollectionStatus();
    status.setComponent(this.collectionOid);
    status.setProductId(UUID.randomUUID().toString());
    status.setStatus("Complete");
    status.setLastModificationDate(new Date());
    status.apply();

    // The invalid product is logged and left out
    JSONObject json = status.toJSON();

    Assert.assertFalse(json.has("productId"));
    Assert.assertFalse(json.has("productName"));
    Assert.assertEquals("Complete", json.getString("status"));
  }

  /*
   * create
   */

  @Test
  @Request
  public void testCreate()
  {
    createTask(WorkflowTaskStatus.COMPLETE.toString());
    createTask(new OrthoProcessingTask(), this.collectionOid, null, ODMStatus.RUNNING.getLabel());

    deleteStatuses();

    CollectionStatus.create();

    CollectionStatus status = getStatusForComponent(this.collectionOid);

    Assert.assertEquals("Processing", status.getStatus());
    Assert.assertNotNull(status.getLastModificationDate());
  }

  @Test
  @Request
  public void testCreateMultipleComponents()
  {
    createTask(WorkflowTaskStatus.ERROR.toString());
    createTask(new WorkflowTask(), this.missionOid, null, WorkflowTaskStatus.COMPLETE.toString());

    deleteStatuses();

    CollectionStatus.create();

    // Unlike updateStatus, create makes a status for every component with tasks
    Assert.assertEquals("Failed", getStatusForComponent(this.collectionOid).getStatus());
    Assert.assertEquals("Complete", getStatusForComponent(this.missionOid).getStatus());
  }

  /*
   * getUserWorkflowTasks
   */

  @Test
  public void testGetUserWorkflowTasks() throws Exception
  {
    testData.execute(() -> {
      // Non-admins only see the statuses of their own tasks
      createTask(new WorkflowTask(), getSessionUser(), this.collectionOid, null, WorkflowTaskStatus.ERROR.toString());

      String oid = getStatusForComponent(this.collectionOid).getOid();

      // Null and invalid paging falls back to the defaults
      Page<CollectionStatus> page = CollectionStatus.getUserWorkflowTasks(null, null, 0);

      Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
      Assert.assertEquals(Integer.valueOf(20), page.getPageSize());
      Assert.assertTrue(page.getResults().stream().anyMatch(s -> s.getOid().equals(oid)));
    });
  }

  @Test
  public void testGetUserWorkflowTasksByStatus() throws Exception
  {
    testData.execute(() -> {
      // Non-admins only see the statuses of their own tasks
      createTask(new WorkflowTask(), getSessionUser(), this.collectionOid, null, WorkflowTaskStatus.ERROR.toString());

      String oid = getStatusForComponent(this.collectionOid).getOid();

      Page<CollectionStatus> failed = CollectionStatus.getUserWorkflowTasks(new JSONArray(Arrays.asList("Failed")).toString(), 1, 20);

      Assert.assertTrue(failed.getResults().stream().anyMatch(s -> s.getOid().equals(oid)));
      Assert.assertTrue(failed.getResults().stream().allMatch(s -> s.getStatus().equals("Failed")));

      Page<CollectionStatus> other = CollectionStatus.getUserWorkflowTasks(new JSONArray(Arrays.asList("Complete", "Processing")).toString(), 1, 20);

      Assert.assertTrue(other.getResults().stream().noneMatch(s -> s.getOid().equals(oid)));
    });
  }

  /*
   * deleteForProduct
   */

  @Test
  @Request
  public void testDeleteForProduct()
  {
    createTask(new WorkflowTask(), this.collectionOid, this.productOid, WorkflowTaskStatus.COMPLETE.toString());
    createTask(new WorkflowTask(), this.missionOid, null, WorkflowTaskStatus.COMPLETE.toString());

    CollectionStatus missionStatus = new CollectionStatus();
    missionStatus.setComponent(this.missionOid);
    missionStatus.setStatus("Complete");
    missionStatus.setLastModificationDate(new Date());
    missionStatus.apply();

    Assert.assertEquals(1, getStatusesForComponent(this.collectionOid).size());

    CollectionStatus.deleteForProduct(Area51DataSet.PRODUCT.getServerObject());

    Assert.assertEquals(0, getStatusesForComponent(this.collectionOid).size());

    // Statuses of other products are kept
    Assert.assertEquals(1, getStatusesForComponent(this.missionOid).size());
  }
}
