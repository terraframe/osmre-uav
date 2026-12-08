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
package gov.geoplatform.uasdm.mock;

import org.mockito.Answers;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import com.runwaysdk.resource.CloseableFile;

import gov.geoplatform.uasdm.odm.ODMServiceIF;
import gov.geoplatform.uasdm.util.FileTestUtils;

/**
 * Default answer for the mocked {@link ODMServiceIF}: every call succeeds, as
 * if a NodeODM server had processed the task. This is what the hand-written
 * MockODMService used to do. Each call builds a new response, so tests do not
 * share response objects.
 *
 * A default answer is part of the mock's settings, so it survives the reset
 * after each test and never has to be stubbed again while ODM tasks running on
 * background threads may be using the mock. Tests can still override it with
 * when(...).
 */
public class ODMServiceDefaultAnswer implements Answer<Object>
{
  @Override
  public Object answer(InvocationOnMock invocation) throws Throwable
  {
    switch (invocation.getMethod().getName())
    {
      case "taskNew":
      case "taskNewInit":
        return new MockNewResponse();
      case "taskNewUpload":
      case "taskNewCommit":
        return new MockODMResponse();
      case "taskInfo":
        return new MockInfoResponse();
      case "taskOutput":
        return new MockTaskOutputResponse();
      case "taskRemove":
        return new MockTaskRemoveResponse();
      case "taskDownload":
        // A zip of the /all test resources, standing in for ODM's all.zip
        // output
        return new CloseableFile(FileTestUtils.createZip(ODMServiceDefaultAnswer.class.getResource("/all").toURI(), "all.zip"), false);
      default:
        return Answers.RETURNS_DEFAULTS.answer(invocation);
    }
  }
}
