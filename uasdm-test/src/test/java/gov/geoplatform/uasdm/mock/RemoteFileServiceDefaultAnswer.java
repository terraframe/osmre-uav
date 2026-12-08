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

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedList;

import org.mockito.Answers;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import gov.geoplatform.uasdm.cog.TiTillerProxy.BBoxView;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.remote.RemoteFileObject;
import gov.geoplatform.uasdm.remote.RemoteFileService;
import gov.geoplatform.uasdm.util.FileTestUtils;
import gov.geoplatform.uasdm.view.SiteObject;
import gov.geoplatform.uasdm.view.SiteObjectsResultSet;

/**
 * Default answer for the mocked {@link RemoteFileService}, matching what the
 * hand-written MockRemoteFileService used to return. Methods not handled here
 * keep Mockito's defaults: void methods do nothing, objectExists returns false,
 * findSuffix returns an empty Optional, and presignUrl and getUrl return null.
 *
 * A default answer is part of the mock's settings, so it survives the reset
 * after each test and never has to be stubbed again while background threads
 * may be using the mock. Tests can still override it with when(...).
 */
public class RemoteFileServiceDefaultAnswer implements Answer<Object>
{
  @Override
  public Object answer(InvocationOnMock invocation) throws Throwable
  {
    Object[] arguments = invocation.getArguments();

    switch (invocation.getMethod().getName())
    {
      case "download":
        // download(String key, File destination) returns the size downloaded
        if (arguments.length == 2 && arguments[1] instanceof File)
        {
          return 0L;
        }

        return getMockFile((String) arguments[0]);
      case "proxy":
        return getMockFile((String) arguments[0]);
      case "uploadFile":
        // Returns the key it was given, as the real service returns the key it
        // uploaded to
        return arguments[1];
      case "getSiteObjects":
        return getSiteObjects((UasComponentIF) arguments[0], (String) arguments[1]);
      case "calculateSize":
        return 1L;
      case "getStacItem":
        return new MockRemoteFileObject(getResource("/stac_item.json"));
      case "getBoundingBox":
        return new BBoxView(-180, -90, 180, 90);
      default:
        return Answers.RETURNS_DEFAULTS.answer(invocation);
    }
  }

  /**
   * An odm_all folder holds a single all.zip; every other folder is empty.
   */
  private static SiteObjectsResultSet getSiteObjects(UasComponentIF component, String folder)
  {
    if (folder != null && folder.contains("odm_all"))
    {
      SiteObject object = new SiteObject();
      object.setComponentId(component.getOid());
      object.setKey(component.getS3location() + "odm_all/all123.zip");
      object.setLastModified(new Date());

      return new SiteObjectsResultSet(1, 1L, 10L, Arrays.asList(object), folder);
    }

    return new SiteObjectsResultSet(0, 1L, 10L, new LinkedList<SiteObject>(), folder);
  }

  /**
   * Metadata files and all.zip archives return test resources; any other key
   * returns an empty file.
   */
  private static RemoteFileObject getMockFile(String key) throws URISyntaxException, IOException
  {
    if (key != null && key.endsWith("metadata.xml"))
    {
      return new MockRemoteFileObject(getResource("/metadata.xml"));
    }
    else if (key != null && key.contains("odm_all"))
    {
      return new MockRemoteFileObject(FileTestUtils.createZip(RemoteFileServiceDefaultAnswer.class.getResource("/all").toURI(), "all.zip"));
    }

    return new MockRemoteFileObject();
  }

  private static File getResource(String name) throws URISyntaxException
  {
    return new File(RemoteFileServiceDefaultAnswer.class.getResource(name).toURI());
  }
}
