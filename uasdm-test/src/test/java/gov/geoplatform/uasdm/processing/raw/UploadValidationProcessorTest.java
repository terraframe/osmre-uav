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
package gov.geoplatform.uasdm.processing.raw;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.ArchiveFileResource;
import com.runwaysdk.resource.FileResource;
import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.WorkflowTaskStatus;
import gov.geoplatform.uasdm.bus.WorkflowAction;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Document;
import gov.geoplatform.uasdm.graph.Mission;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.lidar.LidarProcessConfiguration;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.model.ProcessConfiguration;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration;
import gov.geoplatform.uasdm.processing.raw.UploadValidationProcessor.UploadValidationResult;
import gov.geoplatform.uasdm.resource.EditableArchiveFileResource;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import net.geoprism.GeoprismUser;

/**
 * Tests {@link UploadValidationProcessor}, which checks an uploaded file or
 * archive before it is sent to S3: it renames files to names the collection
 * can hold, excludes unsupported files from an archive, and fails the upload
 * task when nothing valid is left.
 *
 * Archives are wrapped in an {@link EditableArchiveFileResource}, as
 * ImageryProcessingJob does, so the tests can check which files are excluded.
 * The images are small PNGs written by the test, so ImageIO can read them.
 */
public class UploadValidationProcessorTest extends Area51DataTest
{
  private static final String       FAILED_VALIDATION = "The uploaded file did not pass validation. Check the messages for more information.";

  @Rule
  public TemporaryFolder            temp              = new TemporaryFolder();

  @Autowired
  private UploadValidationProcessor processor;

  private Collection                collection;

  private final List<Document>      documents         = new ArrayList<>();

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

  /*
   * Single files
   */

  @Test
  public void testValidImage() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);
      ApplicationFileResource image = new FileResource(writeImage(temp.getRoot(), "image.png"));

      UploadValidationResult result = processor.process(image, task, new ODMProcessConfiguration("test"));

      Assert.assertTrue(result.isValid());
      Assert.assertSame(image, result.getDownstreamFile());

      assertNotFailed(task);
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  @Test
  public void testInvalidProductName() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
      configuration.setProductName("bad name");

      UploadValidationResult result = processor.process(new FileResource(writeImage(temp.getRoot(), "image.png")), task, configuration);

      Assert.assertFalse(result.isValid());

      WorkflowTask reloaded = WorkflowTask.get(task.getOid());

      Assert.assertEquals(WorkflowTaskStatus.ERROR.toString(), reloaded.getStatus());
      Assert.assertTrue(reloaded.getMessage(), reloaded.getMessage().startsWith("Invalid Product Name [bad name]."));
    });
  }

  @Test
  public void testUnsupportedFile() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      UploadValidationResult result = processor.process(new FileResource(writeText(temp.getRoot(), "notes.txt")), task, new ODMProcessConfiguration("test"));

      Assert.assertFalse(result.isValid());

      assertFailed(task, FAILED_VALIDATION);
      assertHasAction(task, TaskActionType.ERROR, "The file [notes.txt] is of an unsupported format and will be ignored.");
    });
  }

  @Test
  public void testUnreadableImage() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      // ImageIO can't read a file which doesn't exist
      ApplicationFileResource missing = new FileResource(new File(temp.getRoot(), "missing.png"));

      UploadValidationResult result = processor.process(missing, task, new ODMProcessConfiguration("test"));

      Assert.assertFalse(result.isValid());

      assertFailed(task, FAILED_VALIDATION);
      assertHasAction(task, TaskActionType.ERROR, "The file [missing.png] is not a valid image file and will be ignored.");
    });
  }

  @Test
  public void testArchiveExcludesUnreadableImages() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put("broken.png", new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00 });

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new ODMProcessConfiguration("test"));

        // The other image is still uploaded, and the task isn't failed
        Assert.assertTrue(result.isValid());
        Assert.assertEquals(List.of("a.png"), getChildNames(archive));

        assertNotFailed(task);
        assertHasAction(task, TaskActionType.ERROR, "The file [broken.png] is not a valid image file and will be ignored.");
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testSpecialCharactersAreReplaced() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);
      File image = writeImage(temp.getRoot(), "my image.png");

      UploadValidationResult result = processor.process(new FileResource(image), task, new ODMProcessConfiguration("test"));

      Assert.assertTrue(result.isValid());

      // The file is renamed in place, and the renamed file goes downstream
      Assert.assertEquals("my_image.png", result.getDownstreamFile().getName());
      Assert.assertTrue(result.getDownstreamFile().getUnderlyingFile().exists());
      Assert.assertFalse(image.exists());

      assertNotFailed(task);
      assertHasAction(task, TaskActionType.ERROR, "The filename [my image.png] contains special characters which will be replaced with an underscore.");
    });
  }

  @Test
  public void testAccessibleSupportIsNotValidated() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(Mission.ACCESSIBLE_SUPPORT);
      ApplicationFileResource file = new FileResource(writeText(temp.getRoot(), "my notes.txt"));

      UploadValidationResult result = processor.process(file, task, new ODMProcessConfiguration("test"));

      // Neither the extension nor the name is checked
      Assert.assertTrue(result.isValid());
      Assert.assertSame(file, result.getDownstreamFile());

      assertNotFailed(task);
      Assert.assertTrue(getActions(task, TaskActionType.ERROR).isEmpty());
    });
  }

  /*
   * Archives
   */

  @Test
  public void testArchiveExcludesUnsupportedFiles() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put("b.png", imageBytes());
      entries.put("notes.txt", textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new ODMProcessConfiguration("test"));

        Assert.assertTrue(result.isValid());
        Assert.assertSame(archive, result.getDownstreamFile());

        Assert.assertEquals(List.of("a.png", "b.png"), getChildNames(archive));

        assertNotFailed(task);
        assertHasAction(task, TaskActionType.ERROR, "The file [notes.txt] is of an unsupported format and will be ignored.");
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testArchiveWithDirectory() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put("inner/b.png", imageBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new ODMProcessConfiguration("test"));

        Assert.assertTrue(result.isValid());

        assertNotFailed(task);
        assertHasAction(task, TaskActionType.INFO, "We will be processing all files located in the directory [inner] inside the uploaded archive.");
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testArchiveWithoutSupportedFiles() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("notes.txt", textBytes());
      entries.put("data.csv", textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new ODMProcessConfiguration("test"));

        Assert.assertFalse(result.isValid());

        WorkflowTask reloaded = WorkflowTask.get(task.getOid());

        Assert.assertEquals(WorkflowTaskStatus.ERROR.toString(), reloaded.getStatus());
        Assert.assertTrue(reloaded.getMessage(), reloaded.getMessage().startsWith("The zip did not contain any files to process."));
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testArchiveNameConflict() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      // Both files end up named a_b.png
      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a b.png", imageBytes());
      entries.put("inner/a_b.png", imageBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new ODMProcessConfiguration("test"));

        // The other file is still uploaded
        Assert.assertTrue(result.isValid());

        assertNotFailed(task);
        Assert.assertTrue(getActions(task, TaskActionType.ERROR).stream().anyMatch(message -> message.startsWith("The filename [a_b.png] conflicts with another name in the uploaded archive.")));
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testGeoLocationFileIsKept() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put(Product.GEO_LOCATION_FILE, textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
        configuration.setIncludeGeoLocationFile(true);

        UploadValidationResult result = processor.process(archive, task, configuration);

        Assert.assertTrue(result.isValid());
        Assert.assertEquals(List.of("a.png", Product.GEO_LOCATION_FILE), getChildNames(archive));
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testGeoLocationFileIsExcludedWhenNotIncluded() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put(Product.GEO_LOCATION_FILE, textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new ODMProcessConfiguration("test"));

        Assert.assertTrue(result.isValid());
        Assert.assertEquals(List.of("a.png"), getChildNames(archive));
        assertHasAction(task, TaskActionType.ERROR, "The file [" + Product.GEO_LOCATION_FILE + "] is of an unsupported format and will be ignored.");
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testCustomGeoLocationFileIsRenamed() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put("locations.txt", textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
        configuration.setIncludeGeoLocationFile(true);
        configuration.setGeoLocationFileName("locations.txt");

        UploadValidationResult result = processor.process(archive, task, configuration);

        Assert.assertTrue(result.isValid());
        Assert.assertEquals(List.of("a.png", Product.GEO_LOCATION_FILE), getChildNames(archive));
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testGroundControlPointFileIsKept() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("a.png", imageBytes());
      entries.put("control.txt", textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        ODMProcessConfiguration configuration = new ODMProcessConfiguration("test");
        configuration.setIncludeGroundControlPointFile(true);
        configuration.setGroundControlPointFileName("control.txt");

        UploadValidationResult result = processor.process(archive, task, configuration);

        Assert.assertTrue(result.isValid());
        Assert.assertEquals(List.of("a.png", Product.GCP_FILE), getChildNames(archive));
      }
      finally
      {
        archive.delete();
      }
    });
  }

  /*
   * Lidar
   */

  @Test
  public void testLidarArchive() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("cloud.laz", textBytes());
      entries.put("a.png", imageBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new LidarProcessConfiguration("test"));

        // Images aren't supported for a lidar upload
        Assert.assertTrue(result.isValid());
        Assert.assertEquals(List.of("cloud.laz"), getChildNames(archive));

        assertNotFailed(task);
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testLidarArchiveWithMultiplePointClouds() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Map<String, byte[]> entries = new LinkedHashMap<>();
      entries.put("first.laz", textBytes());
      entries.put("second.las", textBytes());

      EditableArchiveFileResource archive = createArchive(entries);

      try
      {
        UploadValidationResult result = processor.process(archive, task, new LidarProcessConfiguration("test"));

        Assert.assertFalse(result.isValid());

        assertFailed(task, "The zip file contains more than a single point cloud file.  A Lidar collection can only have one raw point cloud.");
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testLidarArchiveWithDifferentPointCloud() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      createRawDocument("existing.laz");

      WorkflowTask task = createTask(ImageryComponent.RAW);

      EditableArchiveFileResource archive = createArchive(Map.of("new.laz", textBytes()));

      try
      {
        UploadValidationResult result = processor.process(archive, task, new LidarProcessConfiguration("test"));

        Assert.assertFalse(result.isValid());

        assertFailed(task, "The zip file contains a new point cloud file with a different name than an existing point cloud file.  A Lidar collection can only have one raw point cloud.");
      }
      finally
      {
        archive.delete();
      }
    });
  }

  @Test
  public void testLidarArchiveReplacingPointCloud() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      createRawDocument("existing.laz");

      WorkflowTask task = createTask(ImageryComponent.RAW);

      EditableArchiveFileResource archive = createArchive(Map.of("existing.laz", textBytes()));

      try
      {
        UploadValidationResult result = processor.process(archive, task, new LidarProcessConfiguration("test"));

        Assert.assertTrue(result.isValid());

        assertNotFailed(task);
      }
      finally
      {
        archive.delete();
      }
    });
  }

  /*
   * findGlf
   */

  @Test
  public void testFindGlf() throws Exception
  {
    Map<String, byte[]> entries = new LinkedHashMap<>();
    entries.put("a.png", imageBytes());
    entries.put("inner/" + Product.GEO_LOCATION_FILE, textBytes());

    EditableArchiveFileResource archive = createArchive(entries);

    try
    {
      ApplicationFileResource glf = processor.findGlf(archive);

      Assert.assertNotNull(glf);
      Assert.assertEquals(Product.GEO_LOCATION_FILE, glf.getName());
    }
    finally
    {
      archive.delete();
    }
  }

  @Test
  public void testFindGlfWithoutGlf() throws Exception
  {
    EditableArchiveFileResource archive = createArchive(Map.of("a.png", imageBytes()));

    try
    {
      Assert.assertNull(processor.findGlf(archive));
    }
    finally
    {
      archive.delete();
    }
  }

  /*
   * Static methods
   */

  @Test
  public void testCollectionFormat() throws Exception
  {
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      WorkflowTask task = createTask(ImageryComponent.RAW);

      Assert.assertFalse(UploadValidationProcessor.isMultispectral(task));
      Assert.assertFalse(UploadValidationProcessor.isRadiometric(task));
      Assert.assertFalse(UploadValidationProcessor.isVideo(task));
      Assert.assertEquals(collection.getFormat(), UploadValidationProcessor.getCollectionFormat(task));
    });
  }

  /*
   * Helpers
   */

  private WorkflowTask createTask(String uploadTarget)
  {
    WorkflowTask task = (WorkflowTask) collection.createWorkflowTask(UUID.randomUUID().toString(), uploadTarget);
    task.setGeoprismUser(GeoprismUser.getByUsername(Area51DataSet.ADMIN_USER_NAME));
    task.setStatus(WorkflowTaskStatus.PROCESSING.toString());
    task.setMessage("100% complete");
    task.apply();

    return task;
  }

  private void createRawDocument(String name)
  {
    DocumentIF.Metadata metadata = DocumentIF.Metadata.build(null, null, null, null, null, 0L);

    this.documents.add(Document.createIfNotExist(collection, collection.getS3location(null, ImageryComponent.RAW + "/" + name), name, metadata));
  }

  private EditableArchiveFileResource createArchive(Map<String, byte[]> entries) throws IOException
  {
    File zip = temp.newFile(UUID.randomUUID().toString() + ".zip");

    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip)))
    {
      for (Map.Entry<String, byte[]> entry : entries.entrySet())
      {
        out.putNextEntry(new ZipEntry(entry.getKey()));
        out.write(entry.getValue());
        out.closeEntry();
      }
    }

    return new EditableArchiveFileResource(new FileResource(zip));
  }

  private static List<String> getChildNames(ArchiveFileResource archive)
  {
    List<String> names = new ArrayList<>();

    for (ApplicationFileResource child : archive.getChildrenFiles())
    {
      names.add(child.getName());
    }

    return names.stream().sorted().collect(Collectors.toList());
  }

  private static byte[] imageBytes() throws IOException
  {
    File file = File.createTempFile("image", ".png");

    try
    {
      ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", file);

      return Files.readAllBytes(file.toPath());
    }
    finally
    {
      file.delete();
    }
  }

  private static byte[] textBytes()
  {
    return "test".getBytes(StandardCharsets.UTF_8);
  }

  private static File writeImage(File directory, String name) throws IOException
  {
    File file = new File(directory, name);

    Files.write(file.toPath(), imageBytes());

    return file;
  }

  private static File writeText(File directory, String name) throws IOException
  {
    File file = new File(directory, name);

    Files.write(file.toPath(), textBytes());

    return file;
  }

  private static List<String> getActions(WorkflowTask task, TaskActionType type)
  {
    return WorkflowTask.get(task.getOid()).getActions().stream() //
        .filter(action -> type.getType().equals(action.getActionType())) //
        .map(WorkflowAction::getDescription) //
        .collect(Collectors.toList());
  }

  private static void assertHasAction(WorkflowTask task, TaskActionType type, String prefix)
  {
    List<String> actions = getActions(task, type);

    Assert.assertTrue(actions.toString(), actions.stream().anyMatch(message -> message.startsWith(prefix)));
  }

  private static void assertFailed(WorkflowTask task, String message)
  {
    WorkflowTask reloaded = WorkflowTask.get(task.getOid());

    Assert.assertEquals(WorkflowTaskStatus.ERROR.toString(), reloaded.getStatus());
    Assert.assertEquals(message, reloaded.getMessage());
  }

  private static void assertNotFailed(WorkflowTask task)
  {
    WorkflowTask reloaded = WorkflowTask.get(task.getOid());

    Assert.assertEquals(WorkflowTaskStatus.PROCESSING.toString(), reloaded.getStatus());
  }
}
