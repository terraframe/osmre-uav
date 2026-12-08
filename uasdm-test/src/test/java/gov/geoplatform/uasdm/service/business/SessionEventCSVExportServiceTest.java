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
package gov.geoplatform.uasdm.service.business;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.opencsv.CSVReader;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.SessionEventLog;
import gov.geoplatform.uasdm.Util;
import gov.geoplatform.uasdm.service.request.SessionEventService;
import gov.geoplatform.uasdm.test.Area51DataSet;
import net.geoprism.registry.Organization;

public class SessionEventCSVExportServiceTest extends Area51DataTest
{
  private static final String         USER_WITH_ORG    = "csv-export-test-user-org";

  private static final String         USER_WITHOUT_ORG = "csv-export-test-user-no-org";

  @Autowired
  private SessionEventCSVExportService service;

  private List<SessionEventLog>       logs;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    this.logs = new LinkedList<>();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    if (this.logs != null)
    {
      for (SessionEventLog log : this.logs)
      {
        SessionEventLog.get(log.getOid()).delete();
      }
    }

    super.tearDown();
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

    this.logs.add(log);

    return log;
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

  private Organization getOrganization()
  {
    return Area51DataSet.ORGANIZATION.getServerObject().getOrganization();
  }

  private List<String[]> export() throws Exception
  {
    ByteArrayOutputStream os = new ByteArrayOutputStream();

    this.service.export(os);

    try (CSVReader reader = new CSVReader(new InputStreamReader(new ByteArrayInputStream(os.toByteArray()))))
    {
      return reader.readAll();
    }
  }

  private Optional<String[]> findRow(List<String[]> rows, String username)
  {
    return rows.stream().skip(1).filter(row -> row[0].equals(username)).findFirst();
  }

  @Test
  @Request
  public void testToCSVWithOrganization()
  {
    Date date = this.newDate();
    Organization organization = this.getOrganization();

    SessionEventLog log = this.createLog(USER_WITH_ORG, SessionEventService.EventType.LOGIN_SUCCESS.name(), date, organization);

    String[] line = this.service.toCSV(log);

    Assert.assertEquals(4, line.length);
    Assert.assertEquals(USER_WITH_ORG, line[0]);
    Assert.assertEquals(SessionEventService.EventType.LOGIN_SUCCESS.name(), line[1]);
    Assert.assertEquals(Util.formatIso8601(date, true), line[2]);
    Assert.assertEquals(organization.getDisplayLabel().getValue(), line[3]);
  }

  @Test
  @Request
  public void testToCSVWithoutOrganization()
  {
    Date date = this.newDate();

    SessionEventLog log = this.createLog(USER_WITHOUT_ORG, SessionEventService.EventType.LOGIN_FAILURE.name(), date, null);

    String[] line = this.service.toCSV(log);

    Assert.assertEquals(4, line.length);
    Assert.assertEquals(USER_WITHOUT_ORG, line[0]);
    Assert.assertEquals(SessionEventService.EventType.LOGIN_FAILURE.name(), line[1]);
    Assert.assertEquals(Util.formatIso8601(date, true), line[2]);
    Assert.assertNull(line[3]);
  }

  @Test
  @Request
  public void testExportHeader() throws Exception
  {
    List<String[]> rows = this.export();

    Assert.assertFalse(rows.isEmpty());
    Assert.assertArrayEquals(new String[] { SessionEventLog.USERNAME, SessionEventLog.EVENTTYPE, SessionEventLog.EVENTDATE, SessionEventLog.ORGANIZATION }, rows.get(0));
  }

  @Test
  @Request
  public void testExport() throws Exception
  {
    Date date = this.newDate();
    Organization organization = this.getOrganization();

    this.createLog(USER_WITH_ORG, SessionEventService.EventType.LOGIN_SUCCESS.name(), date, organization);
    this.createLog(USER_WITHOUT_ORG, SessionEventService.EventType.LOGIN_FAILURE.name(), date, null);

    List<String[]> rows = this.export();

    // Header plus at least the two logs created by this test
    Assert.assertTrue(rows.size() >= 3);

    String[] withOrg = this.findRow(rows, USER_WITH_ORG).orElseThrow(() -> new AssertionError("Missing row for " + USER_WITH_ORG));

    Assert.assertEquals(4, withOrg.length);
    Assert.assertEquals(SessionEventService.EventType.LOGIN_SUCCESS.name(), withOrg[1]);
    Assert.assertEquals(Util.formatIso8601(date, true), withOrg[2]);
    Assert.assertEquals(organization.getDisplayLabel().getValue(), withOrg[3]);

    String[] withoutOrg = this.findRow(rows, USER_WITHOUT_ORG).orElseThrow(() -> new AssertionError("Missing row for " + USER_WITHOUT_ORG));

    Assert.assertEquals(4, withoutOrg.length);
    Assert.assertEquals(SessionEventService.EventType.LOGIN_FAILURE.name(), withoutOrg[1]);
    Assert.assertEquals(Util.formatIso8601(date, true), withoutOrg[2]);
    Assert.assertEquals("", withoutOrg[3]);
  }
}
