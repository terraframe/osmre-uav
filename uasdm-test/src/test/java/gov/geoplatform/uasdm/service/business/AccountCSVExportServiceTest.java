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
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.opencsv.CSVReader;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.session.Request;
import com.runwaysdk.system.SingleActor;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.UserInfo;
import gov.geoplatform.uasdm.test.Area51DataSet;
import net.geoprism.GeoprismUser;
import net.geoprism.GeoprismUserQuery;
import net.geoprism.account.ExternalProfile;
import net.geoprism.account.ExternalProfileQuery;
import net.geoprism.registry.Organization;

public class AccountCSVExportServiceTest extends Area51DataTest
{
  private static final String[]       HEADER           = new String[] { GeoprismUser.USERNAME, GeoprismUser.FIRSTNAME, GeoprismUser.LASTNAME, UserInfo.ORGANIZATION, GeoprismUser.EMAIL, GeoprismUser.PHONENUMBER, GeoprismUser.OID };

  private static final String         USER_WITH_ORG    = "account-csv-test-org";

  private static final String         USER_WITHOUT_ORG = "account-csv-test-no-org";

  @Autowired
  private AccountCSVExportService service;

  /**
   * Oids of the users created by the test, each followed by the oid of its
   * UserInfo, in the order in which they must be deleted
   */
  private List<String>            created;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    this.created = new LinkedList<>();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    if (this.created != null)
    {
      // UserInfo objects (and their organization relationships) must be
      // deleted before the users they reference
      for (int i = this.created.size() - 1; i >= 0; i--)
      {
        String oid = this.created.get(i);

        if (i % 2 == 1)
        {
          UserInfo.get(oid).delete();
        }
        else
        {
          SingleActor.get(oid).delete();
        }
      }
    }

    super.tearDown();
  }

  /**
   * The export lists external profiles when Keycloak login is required and
   * Geoprism users otherwise, so create the type which will be exported.
   */
  private SingleActor createUser(String username, String phoneNumber, Organization organization)
  {
    SingleActor actor;

    if (AppProperties.requireKeycloakLogin())
    {
      ExternalProfile user = new ExternalProfile();
      user.setRemoteId(username);
      user.setUsername(username);
      user.setFirstName(username + "-first");
      user.setLastName(username + "-last");
      user.setEmail(username + "@test.com");

      if (phoneNumber != null)
      {
        user.setPhoneNumber(phoneNumber);
      }

      user.apply();

      actor = user;
    }
    else
    {
      GeoprismUser user = new GeoprismUser();
      user.setUsername(username);
      user.setPassword("test-password-123");
      user.setFirstName(username + "-first");
      user.setLastName(username + "-last");
      user.setEmail(username + "@test.com");

      if (phoneNumber != null)
      {
        user.setPhoneNumber(phoneNumber);
      }

      user.apply();

      actor = user;
    }

    UserInfo info = new UserInfo();
    info.setGeoprismUser(actor);
    info.apply();

    this.created.add(actor.getOid());
    this.created.add(info.getOid());

    if (organization != null)
    {
      info.addOrganization(organization).apply();
    }

    return actor;
  }

  private long getUserCount()
  {
    if (AppProperties.requireKeycloakLogin())
    {
      return new ExternalProfileQuery(new QueryFactory()).getCount();
    }

    return new GeoprismUserQuery(new QueryFactory()).getCount();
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

  private String[] findRow(List<String[]> rows, String username)
  {
    Optional<String[]> row = rows.stream().skip(1).filter(r -> r[0].equals(username)).findFirst();

    return row.orElseThrow(() -> new AssertionError("Missing row for " + username));
  }

  @Test
  @Request
  public void testExportHeader() throws Exception
  {
    List<String[]> rows = this.export();

    Assert.assertFalse(rows.isEmpty());
    Assert.assertArrayEquals(HEADER, rows.get(0));
  }

  @Test
  @Request
  public void testExportRowCount() throws Exception
  {
    this.createUser(USER_WITH_ORG, null, this.getOrganization());
    this.createUser(USER_WITHOUT_ORG, null, null);

    List<String[]> rows = this.export();

    long count = this.getUserCount();

    // One row per user plus the header
    Assert.assertEquals(count + 1, rows.size());

    for (String[] row : rows)
    {
      Assert.assertEquals(HEADER.length, row.length);
    }
  }

  @Test
  @Request
  public void testExportUserWithOrganization() throws Exception
  {
    Organization organization = this.getOrganization();
    SingleActor user = this.createUser(USER_WITH_ORG, "555-123-4567", organization);

    String[] row = this.findRow(this.export(), USER_WITH_ORG);

    Assert.assertArrayEquals(new String[] { //
        USER_WITH_ORG, //
        USER_WITH_ORG + "-first", //
        USER_WITH_ORG + "-last", //
        organization.getDisplayLabel().getValue(), //
        USER_WITH_ORG + "@test.com", //
        "555-123-4567", //
        user.getOid() //
    }, row);
  }

  @Test
  @Request
  public void testExportUserWithoutOrganization() throws Exception
  {
    SingleActor user = this.createUser(USER_WITHOUT_ORG, null, null);

    String[] row = this.findRow(this.export(), USER_WITHOUT_ORG);

    // Missing organization and phone number are written as empty columns
    Assert.assertArrayEquals(new String[] { //
        USER_WITHOUT_ORG, //
        USER_WITHOUT_ORG + "-first", //
        USER_WITHOUT_ORG + "-last", //
        "", //
        USER_WITHOUT_ORG + "@test.com", //
        "", //
        user.getOid() //
    }, row);
  }
}
