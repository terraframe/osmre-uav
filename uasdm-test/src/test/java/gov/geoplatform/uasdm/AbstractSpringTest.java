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

import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;

import gov.geoplatform.uasdm.config.TestConfig;
import gov.geoplatform.uasdm.odm.ODMServiceIF;
import gov.geoplatform.uasdm.remote.RemoteFileService;

/**
 * Base class for tests which run in the Spring test context. Both annotations
 * are inherited, so subclasses need neither of them.
 *
 * The ODM and remote file services are Mockito mocks defined in
 * {@link TestConfig}. Tests can override their behaviour with when(...) and
 * check calls with verify(...); Spring resets them after each test.
 *
 * Do not declare @MockitoBean or @MockitoSpyBean on a test class: a bean
 * override is part of the context's cache key, so it would start a second
 * context, and static lookups such as ODMFacade.getService() could then
 * resolve beans from the wrong one.
 *
 * @see SpringTestConfiguration
 */
@SpringTestConfiguration
@RunWith(SpringInstanceTestClassRunner.class)
public abstract class AbstractSpringTest
{
  /**
   * Mock of the ODMService, which would otherwise talk to a NodeODM server.
   */
  @Autowired
  protected ODMServiceIF      odmService;

  /**
   * Mock of the S3 service. TestDataSet clears its recorded calls after
   * setting up data, so tests only see the calls they make themselves.
   */
  @Autowired
  protected RemoteFileService remoteFileService;
}
