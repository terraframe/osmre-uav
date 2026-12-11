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
package gov.geoplatform.uasdm.graph;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.stream.Collectors;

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

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.CollectionStatus;
import gov.geoplatform.uasdm.CollectionStatusQuery;
import gov.geoplatform.uasdm.InstanceTestClassListener;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.test.TestUserInfo;

/**
 * The tear down deletes every workflow task. Saving or deleting a task also
 * creates or updates a {@link CollectionStatus}, which the tear down removes.
 */
public class WorkflowTaskTest extends Area51DataTest implements InstanceTestClassListener
{
  private static final String COMPLETE = WorkflowTaskStatus.COMPLETE.toString();

  private static final String ERROR    = WorkflowTaskStatus.ERROR.toString();

  private Site                site;

  private Project             project;

  private Mission             mission;

  private Collection          collection;

  private Product             product;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    site = (Site) Area51DataSet.SITE_AREA_51.getServerObject();
    project = (Project) Area51DataSet.PROJECT_DREAMLAND.getServerObject();
    mission = (Mission) Area51DataSet.MISSION_HAVE_DOUGHNUT.getServerObject();
    collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    product = Area51DataSet.PRODUCT.getServerObject();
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

  /*
   * JSON and labels
   */

  @Test
  @Request
  public void testToJSON()
  {
    WorkflowTask task = createTask(collection.getOid(), null, Area51DataSet.USER_ADMIN, "Test Status");
    task.setUploadId("testID");
    task.apply();

    WorkflowAction action = new WorkflowAction();
    action.setActionType("TEST");
    action.setDescription("TEST");
    action.setWorkflowTask(task);
    action.apply();

    JSONObject json = task.toJSON();

    Assert.assertTrue(json.has("actions"));
    Assert.assertEquals(task.getTaskLabel(), json.getString("label"));

    JSONArray actions = json.getJSONArray("actions");

    Assert.assertEquals(1, actions.length());
  }

  @Test
  @Request
  public void testToJSONComponentFields()
  {
    WorkflowTask task = createTask(collection.getOid(), null, Area51DataSet.USER_ADMIN, COMPLETE);
    task.setUploadId("testID");
    task.setMessage("Test message");
    task.apply();

    JSONObject json = task.toJSON();

    Assert.assertEquals(task.getOid(), json.getString("oid"));
    Assert.assertEquals("testID", json.getString("uploadId"));
    Assert.assertEquals("Test message", json.getString("message"));
    Assert.assertEquals(COMPLETE, json.getString("status"));
    Assert.assertEquals(collection.getOid(), json.getString("collection"));
    Assert.assertEquals(collection.getName(), json.getString("collectionLabel"));
    Assert.assertTrue(json.has("createDate"));
    Assert.assertTrue(json.has("lastUpdateDate"));

    // The ancestors are ordered from the root down
    JSONArray ancestors = json.getJSONArray("ancestors");

    Assert.assertEquals(3, ancestors.length());
    Assert.assertEquals(site.getName(), ancestors.getString(0));
    Assert.assertEquals(project.getName(), ancestors.getString(1));
    Assert.assertEquals(mission.getName(), ancestors.getString(2));

    // The collection's metadata has a sensor
    Assert.assertEquals(Area51DataSet.SENSOR.getName(), json.getString("sensorName"));
  }

  @Test
  @Request
  public void testToJSONNonCollection()
  {
    WorkflowTask task = createTask(mission.getOid(), product.getOid(), Area51DataSet.USER_ADMIN, COMPLETE);
    task.apply();

    JSONObject json = task.toJSON();

    Assert.assertEquals(mission.getOid(), json.getString("collection"));
    Assert.assertEquals(mission.getName(), json.getString("collectionLabel"));
    Assert.assertEquals(2, json.getJSONArray("ancestors").length());

    // Only collections have a sensor
    Assert.assertFalse(json.has("sensorName"));
  }

  @Test
  @Request
  public void testNormalizedStatus()
  {
    WorkflowTask task = createTask(collection.getOid(), null, Area51DataSet.USER_ADMIN, null);

    task.setStatus(ERROR);
    Assert.assertEquals(ODMStatus.FAILED.getLabel(), task.getNormalizedStatus());

    task.setStatus(WorkflowTaskStatus.STARTED.toString());
    Assert.assertEquals(WorkflowTaskStatus.PROCESSING.toString(), task.getNormalizedStatus());

    task.setStatus(ODMStatus.RUNNING.getLabel());
    Assert.assertEquals(WorkflowTaskStatus.PROCESSING.toString(), task.getNormalizedStatus());

    task.setStatus("Pending");
    Assert.assertEquals(WorkflowTaskStatus.QUEUED.toString(), task.getNormalizedStatus());

    // Any other status is unchanged
    task.setStatus(COMPLETE);
    Assert.assertEquals(COMPLETE, task.getNormalizedStatus());

    // Runway stores a null status as an empty string
    task.setStatus(null);
    Assert.assertEquals("", task.getNormalizedStatus());
  }

  @Test
  @Request
  public void testComponentLabels()
  {
    WorkflowTask task = createTask(collection.getOid(), null, Area51DataSet.USER_ADMIN, COMPLETE);

    Assert.assertEquals(collection.getOid(), task.getComponentInstance().getOid());
    Assert.assertEquals(collection.getOid(), task.getImageryComponent().getOid());
    Assert.assertEquals(collection.getName(), task.getComponentLabel());

    String expected = String.join(", ", site.getName(), project.getName(), mission.getName(), collection.getName());

    Assert.assertEquals(expected, task.getDetailedComponentLabel());
  }

  /*
   * Tasks of a component or product
   */

  @Test
  @Request
  public void testGetTasksForComponent()
  {
    WorkflowTask first = createAndApply(collection.getOid(), null, Area51DataSet.USER_ADMIN, COMPLETE);
    waitForNextCreateDate();
    WorkflowTask second = createAndApply(collection.getOid(), null, Area51DataSet.USER_ADMIN, ERROR);
    createAndApply(mission.getOid(), product.getOid(), Area51DataSet.USER_ADMIN, COMPLETE);

    List<? extends WorkflowTask> tasks = WorkflowTask.getTasksForComponent(collection.getOid());

    // Only the tasks of the collection, newest first
    Assert.assertEquals(Arrays.asList(second.getOid(), first.getOid()), oids(tasks));
  }

  @Test
  @Request
  public void testGetTasksForProduct()
  {
    WorkflowTask first = createAndApply(mission.getOid(), product.getOid(), Area51DataSet.USER_ADMIN, COMPLETE);
    waitForNextCreateDate();
    WorkflowTask second = createAndApply(mission.getOid(), product.getOid(), Area51DataSet.USER_ADMIN, ERROR);
    createAndApply(collection.getOid(), null, Area51DataSet.USER_ADMIN, COMPLETE);

    List<? extends WorkflowTask> tasks = WorkflowTask.getTasksForProduct(product.getOid());

    // Only the tasks of the product, newest first
    Assert.assertEquals(Arrays.asList(second.getOid(), first.getOid()), oids(tasks));
  }

  @Test
  @Request
  public void testGetTasksForComponentNone()
  {
    Assert.assertEquals(0, WorkflowTask.getTasksForComponent(collection.getOid()).size());
    Assert.assertEquals(0, WorkflowTask.getTasksForProduct(product.getOid()).size());
  }

  @Test
  @Request
  public void testGetComponentTasks()
  {
    WorkflowTask collectionTask = createAndApply(collection.getOid(), null, Area51DataSet.USER_ADMIN, COMPLETE);
    WorkflowTask productTask = createAndApply(mission.getOid(), product.getOid(), Area51DataSet.USER_ADMIN, COMPLETE);

    // A collection returns its own tasks, even if a product is given
    Assert.assertEquals(Arrays.asList(collectionTask.getOid()), oids(WorkflowTask.getComponentTasks(collection.getOid(), null)));
    Assert.assertEquals(Arrays.asList(collectionTask.getOid()), oids(WorkflowTask.getComponentTasks(collection.getOid(), product.getOid())));

    // Any other component returns the tasks of the product
    Assert.assertEquals(Arrays.asList(productTask.getOid()), oids(WorkflowTask.getComponentTasks(mission.getOid(), product.getOid())));

    // Without a component, a product returns its tasks
    Assert.assertEquals(Arrays.asList(productTask.getOid()), oids(WorkflowTask.getComponentTasks(null, product.getOid())));
  }

  /*
   * Tasks of the current user
   */

  @Test
  @Request
  public void testIsShowUserOnlyWithoutSession()
  {
    Assert.assertTrue(WorkflowTask.isShowUserOnly());
  }

  @Test
  public void testIsShowUserOnly()
  {
    execute(() -> Assert.assertFalse(WorkflowTask.isShowUserOnly()));

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> Assert.assertTrue(WorkflowTask.isShowUserOnly()));
  }

  @Test
  public void testGetUserWorkflowTasksCount()
  {
    createUserTasks();

    // An admin sees every task
    execute(() -> {
      Assert.assertEquals(3, WorkflowTask.getUserWorkflowTasksCount(null));
      Assert.assertEquals(3, WorkflowTask.getUserWorkflowTasksCount("[]"));
      Assert.assertEquals(2, WorkflowTask.getUserWorkflowTasksCount("[\"" + COMPLETE + "\"]"));
      Assert.assertEquals(3, WorkflowTask.getUserWorkflowTasksCount("[\"" + COMPLETE + "\", \"" + ERROR + "\"]"));
    });

    // Any other user only sees their own tasks
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Assert.assertEquals(2, WorkflowTask.getUserWorkflowTasksCount(null));
      Assert.assertEquals(1, WorkflowTask.getUserWorkflowTasksCount("[\"" + COMPLETE + "\"]"));
      Assert.assertEquals(1, WorkflowTask.getUserWorkflowTasksCount("[\"" + ERROR + "\"]"));
    });
  }

  @Test
  public void testGetUserWorkflowComponentCount()
  {
    createUserTasks();

    // The count is of distinct components, not of tasks
    execute(() -> {
      Assert.assertEquals(Long.valueOf(2), WorkflowTask.getUserWorkflowComponentCount(null));
      Assert.assertEquals(Long.valueOf(2), WorkflowTask.getUserWorkflowComponentCount("[\"" + COMPLETE + "\"]"));
      Assert.assertEquals(Long.valueOf(1), WorkflowTask.getUserWorkflowComponentCount("[\"" + ERROR + "\"]"));
      Assert.assertEquals(Long.valueOf(0), WorkflowTask.getUserWorkflowComponentCount("[\"" + WorkflowTaskStatus.QUEUED + "\"]"));
    });

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Assert.assertEquals(Long.valueOf(1), WorkflowTask.getUserWorkflowComponentCount(null));
      Assert.assertEquals(Long.valueOf(1), WorkflowTask.getUserWorkflowComponentCount("[\"" + ERROR + "\"]"));
    });
  }

  @Test
  public void testGetUserWorkflowComponents()
  {
    createUserTasks();

    final String collectionOid = collection.getOid();
    final String missionOid = mission.getOid();

    execute(() -> {
      // Components are ordered by their newest task
      Assert.assertEquals(Arrays.asList(missionOid, collectionOid), WorkflowTask.getUserWorkflowComponents(null, 1, 10));

      // Paging
      Assert.assertEquals(Arrays.asList(missionOid), WorkflowTask.getUserWorkflowComponents(null, 1, 1));
      Assert.assertEquals(Arrays.asList(collectionOid), WorkflowTask.getUserWorkflowComponents(null, 2, 1));

      // Status filter
      Assert.assertEquals(Arrays.asList(collectionOid), WorkflowTask.getUserWorkflowComponents("[\"" + ERROR + "\"]", 1, 10));
    });

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Assert.assertEquals(Arrays.asList(collectionOid), WorkflowTask.getUserWorkflowComponents(null, 1, 10));
    });
  }

  @Test
  public void testGetUserWorkflowComponentsWithoutPaging()
  {
    createUserTasks();

    final String collectionOid = collection.getOid();
    final String missionOid = mission.getOid();

    execute(() -> {
      // Without paging every component is returned
      Assert.assertEquals(Arrays.asList(missionOid, collectionOid), WorkflowTask.getUserWorkflowComponents(null, null, null));
      Assert.assertEquals(Arrays.asList(collectionOid), WorkflowTask.getUserWorkflowComponents("[\"" + ERROR + "\"]", null, null));

      // Paging needs both a page number and a page size
      Assert.assertEquals(Arrays.asList(missionOid, collectionOid), WorkflowTask.getUserWorkflowComponents(null, 1, null));
      Assert.assertEquals(Arrays.asList(missionOid, collectionOid), WorkflowTask.getUserWorkflowComponents(null, null, 1));
    });

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Assert.assertEquals(Arrays.asList(collectionOid), WorkflowTask.getUserWorkflowComponents(null, null, null));
    });
  }

  @Test
  public void testGetUserWorkflowTasksWithoutPaging()
  {
    List<String> created = createUserTasks();

    execute(() -> {
      Page<WorkflowTask> page = WorkflowTask.getUserWorkflowTasks(null, null, null);

      Assert.assertEquals(Long.valueOf(2), page.getCount());
      Assert.assertNull(page.getPageNumber());
      Assert.assertNull(page.getPageSize());
      Assert.assertEquals(new HashSet<>(created), new HashSet<>(oids(page.getResults())));
    });
  }

  @Test
  public void testGetUserWorkflowTasks()
  {
    List<String> created = createUserTasks();

    final String missionTask = created.get(2);

    execute(() -> {
      Page<WorkflowTask> page = WorkflowTask.getUserWorkflowTasks(null, 1, 10);

      Assert.assertEquals(Long.valueOf(2), page.getCount());
      Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
      Assert.assertEquals(Integer.valueOf(10), page.getPageSize());
      Assert.assertEquals(new HashSet<>(created), new HashSet<>(oids(page.getResults())));

      // The page only has the tasks of the components on that page, which is
      // the mission because it has the newest task
      page = WorkflowTask.getUserWorkflowTasks(null, 1, 1);

      Assert.assertEquals(Long.valueOf(2), page.getCount());
      Assert.assertEquals(Arrays.asList(missionTask), oids(page.getResults()));
    });
  }

  @Test
  public void testGetUserWorkflowTasksStatusFilter()
  {
    List<String> created = createUserTasks();

    execute(() -> {
      // The status filter selects components, and every task of those
      // components is returned, whatever its status
      Page<WorkflowTask> page = WorkflowTask.getUserWorkflowTasks("[\"" + ERROR + "\"]", 1, 10);

      Assert.assertEquals(Long.valueOf(1), page.getCount());
      Assert.assertEquals(new HashSet<>(created.subList(0, 2)), new HashSet<>(oids(page.getResults())));
    });
  }

  @Test
  public void testGetUserWorkflowTasksNone()
  {
    execute(() -> {
      Page<WorkflowTask> page = WorkflowTask.getUserWorkflowTasks(null, 1, 10);

      Assert.assertEquals(Long.valueOf(0), page.getCount());
      Assert.assertEquals(0, page.getResults().size());
    });
  }

  @Test
  public void testGetUserWorkflowTasksUserOnly()
  {
    List<String> created = createUserTasks();

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      Page<WorkflowTask> page = WorkflowTask.getUserWorkflowTasks(null, 1, 10);

      Assert.assertEquals(Long.valueOf(1), page.getCount());
      Assert.assertEquals(new HashSet<>(created.subList(0, 2)), new HashSet<>(oids(page.getResults())));
    });
  }

  /*
   * Deleting
   */

  @Test
  @Request
  public void testDelete()
  {
    WorkflowTask task = createAndApply(collection.getOid(), null, Area51DataSet.USER_ADMIN, COMPLETE);

    WorkflowTask.get(task.getOid()).delete();

    Assert.assertEquals(0, WorkflowTask.getTasksForComponent(collection.getOid()).size());
  }

  /*
   * Helpers for the tests above
   */

  /**
   * Creates three tasks, oldest first:
   * <ol>
   * <li>A complete task of the collection for the standard user</li>
   * <li>A failed task of the collection for the standard user</li>
   * <li>A complete task of the mission's product for the admin user, created
   * at least a second after the others so it is the newest</li>
   * </ol>
   *
   * @return the oids of the tasks, in the order above
   */
  @Request
  private List<String> createUserTasks()
  {
    WorkflowTask first = createAndApply(collection.getOid(), null, Area51DataSet.USER_STANDARD, COMPLETE);
    WorkflowTask second = createAndApply(collection.getOid(), null, Area51DataSet.USER_STANDARD, ERROR);
    waitForNextCreateDate();
    WorkflowTask third = createAndApply(mission.getOid(), product.getOid(), Area51DataSet.USER_ADMIN, COMPLETE);

    return Arrays.asList(first.getOid(), second.getOid(), third.getOid());
  }

  private static WorkflowTask createTask(String componentOid, String productOid, TestUserInfo user, String status)
  {
    WorkflowTask task = new WorkflowTask();
    task.setGeoprismUser(user.getServerObject());
    task.setComponent(componentOid);
    task.setProductId(productOid);
    task.setUploadId("upload");
    task.setStatus(status);
    task.setTaskLabel("Test label");

    return task;
  }

  private static WorkflowTask createAndApply(String componentOid, String productOid, TestUserInfo user, String status)
  {
    WorkflowTask task = createTask(componentOid, productOid, user, status);
    task.apply();

    return task;
  }

  /**
   * Tasks are ordered by their create date, which is only stored to the
   * second, and it is a system attribute so a test can't set it. Waits long
   * enough that the next task is created in a later second.
   */
  private static void waitForNextCreateDate()
  {
    try
    {
      Thread.sleep(1100);
    }
    catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();
    }
  }

  private static List<String> oids(List<? extends WorkflowTask> tasks)
  {
    return tasks.stream().map(WorkflowTask::getOid).collect(Collectors.toList());
  }

  private static List<String> oids(JSONArray tasks)
  {
    List<String> oids = new LinkedList<>();

    for (int i = 0; i < tasks.length(); i++)
    {
      oids.add(tasks.getJSONObject(i).getString("oid"));
    }

    return oids;
  }

  private void deleteStatuses()
  {
    CollectionStatusQuery query = new CollectionStatusQuery(new QueryFactory());
    query.WHERE(OR.get(query.getComponent().EQ(collection.getOid()), query.getComponent().EQ(mission.getOid()), query.getProductId().EQ(product.getOid())));

    try (OIterator<? extends CollectionStatus> it = query.getIterator())
    {
      for (CollectionStatus status : it.getAll())
      {
        status.delete();
      }
    }
  }
}
