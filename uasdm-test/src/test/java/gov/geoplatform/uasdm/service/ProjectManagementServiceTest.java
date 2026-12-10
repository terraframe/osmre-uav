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
package gov.geoplatform.uasdm.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.resource.ArchiveFileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Document;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.processing.ExcludeSiteObjectPredicate;
import gov.geoplatform.uasdm.service.request.ProjectManagementService;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;

/**
 * Tests {@link ProjectManagementService#downloadAllImagery}, which zips the
 * raw images of a collection to rerun ODM on them.
 *
 * The images are the collection's raw documents; their content comes from the
 * mocked S3 service, which returns empty files. The Fishbed collection already
 * has a raw test.jpg.
 */
public class ProjectManagementServiceTest extends Area51DataTest
{
  @Autowired
  private ProjectManagementService service;

  private Collection               collection;

  private final List<Document>     documents = new ArrayList<>();

  @Override
  @Before
  @Request
  public void setUp()
  {
    testData.setUpInstanceData();

    testData.logIn();

    this.collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    for (Document document : this.documents)
    {
      document.delete(false);
    }

    testData.logOut();

    testData.tearDownInstanceData();
  }

  @Test
  public void testDownloadAllImageryKeepsNames() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      createRawDocument("DJI_0001.JPG");
      createRawDocument("Mixed_0002.Jpg");

      try (ArchiveFileResource archive = service.downloadAllImagery(collection, null))
      {
        // The names must be identical to the names in S3, so they match the
        // names in the geo location file and the raw documents
        Assert.assertEquals(List.of("DJI_0001.JPG", "Mixed_0002.Jpg", "test.jpg"), sorted(ProjectManagementService.fileNamesInArchive(archive)));
      }
    });
  }

  @Test
  public void testDownloadAllImageryExcludes() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      createRawDocument("DJI_0001.JPG");
      createRawDocument("DJI_0002.JPG");

      try (ArchiveFileResource archive = service.downloadAllImagery(collection, new ExcludeSiteObjectPredicate(Set.of("DJI_0001.JPG"))))
      {
        Assert.assertEquals(List.of("DJI_0002.JPG", "test.jpg"), sorted(ProjectManagementService.fileNamesInArchive(archive)));
      }
    });
  }

  /*
   * Helpers
   */

  private void createRawDocument(String name)
  {
    DocumentIF.Metadata metadata = DocumentIF.Metadata.build(null, null, null, null, null, 0L);

    this.documents.add(Document.createIfNotExist(collection, collection.getS3location(null, ImageryComponent.RAW + "/" + name), name, metadata));
  }

  private static List<String> sorted(Set<String> values)
  {
    return values.stream().sorted().collect(Collectors.toList());
  }
}
