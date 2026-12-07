/**
 * Copyright 2020 The Department of Interior
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package gov.geoplatform.uasdm.odm;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Assert;
import org.junit.Test;

import com.opencsv.exceptions.CsvValidationException;
import com.runwaysdk.resource.ArchiveFileResource;
import com.runwaysdk.resource.FileResource;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.odm.ODMFacade.ODMProcessingPayload;
import gov.geoplatform.uasdm.util.FileTestUtils;

public class ODMFacadeTest extends AbstractSpringTest
{
  /**
   * Every file in the /raw test folder. All of them are supported raw
   * extensions: ODM can process videos as well as images.
   */
  private static final Set<String> RAW_FILES = new HashSet<>(Arrays.asList("DJI_0583.jpeg", "DJI_0593.jpeg", "DJI_0603.jpeg", "DJI_0605.jpeg", "SampleVideo_1280x720_5mb.mp4"));

  @Test
  public void testFilterZip() throws IOException, URISyntaxException, CsvValidationException
  {
    File file = FileTestUtils.createZip(this.getClass().getResource("/raw").toURI());

    final ArchiveFileResource resource = new ArchiveFileResource(new FileResource(file));

    try (final ODMProcessingPayload payload = ODMFacade.filterAndExtract(resource, new ODMProcessConfiguration("test"), null))
    {
      assertRawImages(payload);
    }
  }

  @Test
  public void testFilterTarGz() throws IOException, URISyntaxException, CsvValidationException
  {
    File file = FileTestUtils.createTarGz(this.getClass().getResource("/raw").toURI());

    final ArchiveFileResource resource = new ArchiveFileResource(new FileResource(file));

    try (final ODMProcessingPayload payload = ODMFacade.filterAndExtract(resource, new ODMProcessConfiguration("test"), null))
    {
      assertRawImages(payload);
    }
  }

  private void assertRawImages(ODMProcessingPayload payload)
  {
    Assert.assertTrue(payload.getArchive().getContents().size() > 0);

    Assert.assertEquals(RAW_FILES, payload.getImageNames());
    Assert.assertEquals(RAW_FILES.size(), payload.getRawCount());

    // No geo location or ground control point file in /raw
    Assert.assertNull(payload.getGeoLocationFile());
    Assert.assertNull(payload.getGroundControlPointFile());
  }
}
