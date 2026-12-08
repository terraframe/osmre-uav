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

import java.util.Date;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.model.Page;
import gov.geoplatform.uasdm.service.request.SessionEventService.EventType;
import gov.geoplatform.uasdm.test.Area51DataSet;
import net.geoprism.GeoprismUser;
import net.geoprism.registry.Organization;

public class SessionEventLogTest extends Area51DataTest
{
  private static final String USERNAME_PREFIX = "session-event-log-test-";

  private static final String USER_WITH_ORG   = USERNAME_PREFIX + "org";

  private static final String USER_NO_ORG     = USERNAME_PREFIX + "no-org";

  private static final String USER_FAILURE    = USERNAME_PREFIX + "failure";

  @Override
  @After
  @Request
  public void tearDown()
  {
    // Remove every log created by these tests before the test users are
    // deleted, since the logs may reference them
    for (SessionEventLog log : this.getLogs(USERNAME_PREFIX + "%"))
    {
      log.delete();
    }

    super.tearDown();
  }

  private List<? extends SessionEventLog> getLogs(String username)
  {
    SessionEventLogQuery query = new SessionEventLogQuery(new QueryFactory());
    query.WHERE(query.getUsername().LIKE(username));
    query.ORDER_BY_DESC(query.getEventDate());

    try (OIterator<? extends SessionEventLog> it = query.getIterator())
    {
      return it.getAll();
    }
  }

  private SessionEventLog getLog(String username)
  {
    List<? extends SessionEventLog> logs = this.getLogs(username);

    Assert.assertEquals("Expected exactly one log for " + username, 1, logs.size());

    return logs.get(0);
  }

  /**
   * Runway persists date times at second precision, so strip the milliseconds
   * to allow exact comparison of the formatted value.
   */
  private Date newDate()
  {
    long now = System.currentTimeMillis();

    return new Date(now - ( now % 1000 ));
  }

  private SessionEventLog createLog(String username, String eventType, Date date, Organization organization)
  {
    SessionEventLog log = new SessionEventLog();
    log.setUsername(username);
    log.setEventType(eventType);
    log.setEventDate(date);

    if (organization != null)
    {
      log.setOrganization(organization);
    }

    log.apply();

    return log;
  }

  private Organization getOrganization()
  {
    return Area51DataSet.ORGANIZATION.getServerObject().getOrganization();
  }

  @Test
  @Request
  public void testToJSONWithOrganization()
  {
    Date date = this.newDate();
    Organization organization = this.getOrganization();

    SessionEventLog log = this.createLog(USER_WITH_ORG, EventType.LOGIN_SUCCESS.name(), date, organization);

    JSONObject object = log.toJSON();

    Assert.assertEquals(USER_WITH_ORG, object.getString(SessionEventLog.USERNAME));
    Assert.assertEquals(EventType.LOGIN_SUCCESS.name(), object.getString(SessionEventLog.EVENTTYPE));
    Assert.assertEquals(Util.formatIso8601(date, true), object.getString(SessionEventLog.EVENTDATE));
    Assert.assertEquals(organization.getDisplayLabel().getValue(), object.getString(SessionEventLog.ORGANIZATION));
  }

  @Test
  @Request
  public void testToJSONWithoutOrganization()
  {
    Date date = this.newDate();

    SessionEventLog log = this.createLog(USER_NO_ORG, EventType.LOGIN_FAILURE.name(), date, null);

    JSONObject object = log.toJSON();

    Assert.assertEquals(USER_NO_ORG, object.getString(SessionEventLog.USERNAME));
    Assert.assertEquals(EventType.LOGIN_FAILURE.name(), object.getString(SessionEventLog.EVENTTYPE));
    Assert.assertEquals(Util.formatIso8601(date, true), object.getString(SessionEventLog.EVENTDATE));
    Assert.assertFalse(object.has(SessionEventLog.ORGANIZATION));
  }

  @Test
  @Request
  public void testLogFailure()
  {
    SessionEventLog.log(EventType.LOGIN_FAILURE.name(), USER_FAILURE, null);

    SessionEventLog log = this.getLog(USER_FAILURE);

    Assert.assertEquals(USER_FAILURE, log.getUsername());
    Assert.assertEquals(EventType.LOGIN_FAILURE.name(), log.getEventType());
    Assert.assertNotNull(log.getEventDate());
    Assert.assertTrue(log.getGeoprismUserOid() == null || log.getGeoprismUserOid().isEmpty());
    Assert.assertTrue(log.getOrganizationOid() == null || log.getOrganizationOid().isEmpty());
  }

  @Test
  @Request
  public void testLogSuccess()
  {
    // The test user's name does not start with the prefix, so give the log a
    // prefixed username to ensure it is cleaned up in tearDown
    String username = USERNAME_PREFIX + "success";
    GeoprismUser user = Area51DataSet.USER_ADMIN.getServerObject();

    SessionEventLog.log(EventType.LOGIN_SUCCESS.name(), username, user.getOid());

    SessionEventLog log = this.getLog(username);

    Assert.assertEquals(username, log.getUsername());
    Assert.assertEquals(EventType.LOGIN_SUCCESS.name(), log.getEventType());
    Assert.assertNotNull(log.getEventDate());
    Assert.assertEquals(user.getOid(), log.getGeoprismUserOid());

    // The test user has no UserInfo, so no organization is assigned
    Assert.assertTrue(log.getOrganizationOid() == null || log.getOrganizationOid().isEmpty());
  }

  @Test
  @Request
  public void testPage()
  {
    Date date = this.newDate();

    this.createLog(USER_WITH_ORG, EventType.LOGIN_SUCCESS.name(), new Date(date.getTime() - 60000), this.getOrganization());
    this.createLog(USER_NO_ORG, EventType.LOGIN_FAILURE.name(), new Date(date.getTime() + 60000), null);

    Page<SessionEventLog> page = SessionEventLog.page(1, 1);

    Assert.assertEquals(Integer.valueOf(1), page.getPageNumber());
    Assert.assertEquals(Integer.valueOf(1), page.getPageSize());
    Assert.assertTrue(page.getCount() >= 2);
    Assert.assertEquals(1, page.getResults().size());

    // Second page with a page size of 1 is the next most recent event
    Page<SessionEventLog> second = SessionEventLog.page(2, 1);

    Assert.assertEquals(page.getCount(), second.getCount());
    Assert.assertEquals(1, second.getResults().size());
    Assert.assertFalse(page.getResults().get(0).getEventDate().before(second.getResults().get(0).getEventDate()));

    JSONObject json = page.toJSON();
    JSONArray resultSet = json.getJSONArray("resultSet");

    Assert.assertEquals(1, resultSet.length());
    Assert.assertEquals(page.getCount().longValue(), json.getLong("count"));
  }

  @Test
  @Request
  public void testPageOrderedByEventDateDesc()
  {
    Date date = this.newDate();

    // Dates far in the future so these logs are the most recent in the table
    Date older = new Date(date.getTime() + 1000L * 60 * 60 * 24 * 365 * 100);
    Date newer = new Date(older.getTime() + 60000);

    this.createLog(USER_WITH_ORG, EventType.LOGIN_SUCCESS.name(), older, this.getOrganization());
    this.createLog(USER_NO_ORG, EventType.LOGIN_FAILURE.name(), newer, null);

    Page<SessionEventLog> page = SessionEventLog.page(1, 2);
    List<SessionEventLog> results = page.getResults();

    Assert.assertEquals(2, results.size());
    Assert.assertEquals(USER_NO_ORG, results.get(0).getUsername());
    Assert.assertEquals(USER_WITH_ORG, results.get(1).getUsername());
  }
}
