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
package gov.geoplatform.uasdm.processing.gcp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.FileResource;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;

/**
 * Tests {@link ODMGroundControlPointFileValidator}, which checks a ground
 * control point file in the ODM format against the images in the collection.
 *
 * Each line after the header is: longitude latitude elevation image_x image_y
 * image_name, optionally followed by more columns.
 *
 * @see <a href="https://docs.opendronemap.org/gcp/#gcp-file-format">GCP file
 *      format</a>
 */
public class ODMGroundControlPointFileValidatorTest extends AbstractSpringTest
{
  private static final String      HEADER = "EPSG:4326";

  private static final Set<String> IMAGES = Set.of("DJI_0001.JPG", "DJI_0002.JPG");

  @Rule
  public TemporaryFolder           temp   = new TemporaryFolder();

  @Test
  public void testValidFile() throws Exception
  {
    List<String> errors = validate(HEADER, //
        "-92.5 47.6 589.3 100 200 DJI_0001.JPG", //
        "-92.6 47.7 590.1 1500.5 2000.25 DJI_0002.JPG", //
        "-92.6 47.7 590.1 300 400 DJI_0002.JPG gcp1 extra columns");

    Assert.assertEquals(List.of(), errors);
  }

  @Test
  public void testHeaderOnly() throws Exception
  {
    Assert.assertEquals(List.of(), validate(HEADER));
  }

  @Test
  public void testHeaderWithWhitespace() throws Exception
  {
    Assert.assertEquals(List.of(), validate("  " + HEADER + " ", "-92.5 47.6 589.3 100 200 DJI_0001.JPG"));
  }

  @Test
  public void testInvalidHeader() throws Exception
  {
    List<String> errors = validate("EPSG:32615", "-92.5 47.6 589.3 100 200 DJI_0001.JPG");

    Assert.assertEquals(List.of("First line must be 'EPSG:4326'"), errors);
  }

  @Test
  public void testEmptyFile() throws Exception
  {
    File file = new File(temp.newFolder(), Product.GCP_FILE);
    file.createNewFile();

    GroundControlPointValidationResults results = new ODMGroundControlPointFileValidator(FileFormat.ODM, new FileResource(file), IMAGES).validate();

    Assert.assertEquals(List.of("First line must be 'EPSG:4326'"), results.getErrors());
  }

  @Test
  public void testWhitespaceAroundValues() throws Exception
  {
    List<String> errors = validate(HEADER, //
        "  -92.5 47.6 589.3 100 200 DJI_0001.JPG", //
        "\t-92.6\t47.7\t590.1\t300\t400\tDJI_0002.JPG\t");

    Assert.assertEquals(List.of(), errors);
  }

  @Test
  public void testBlankLinesAreSkipped() throws Exception
  {
    // Line numbers still count the blank lines
    List<String> errors = validate(HEADER, //
        "-92.5 47.6 589.3 100 200 DJI_0001.JPG", //
        "", //
        "   ", //
        "-92.6 47.7 590.1 300 400 other.jpg", //
        "", //
        "");

    Assert.assertEquals(List.of("Line [5] references an image which does not exist. Image names must match exactly and are case sensitive."), errors);
  }

  @Test
  public void testMissingValues() throws Exception
  {
    // No image name
    List<String> errors = validate(HEADER, "-92.5 47.6 589.3 100 200");

    Assert.assertEquals(List.of("Line [2] must contain at least six values."), errors);
  }

  @Test
  public void testNonNumericValues() throws Exception
  {
    List<String> errors = validate(HEADER, //
        "west 47.6 589.3 100 200 DJI_0001.JPG", //
        "-92.5 north 589.3 100 200 DJI_0001.JPG", //
        "-92.5 47.6 high 100 200 DJI_0001.JPG", //
        "-92.5 47.6 589.3 left 200 DJI_0001.JPG", //
        "-92.5 47.6 589.3 100 top DJI_0001.JPG");

    Assert.assertEquals(List.of( //
        "Line [2] contains a non-numeric longitude.", //
        "Line [3] contains a non-numeric latitude.", //
        "Line [4] contains a non-numeric value.", //
        "Line [5] contains a non-numeric value.", //
        "Line [6] contains a non-numeric value."), errors);
  }

  @Test
  public void testCoordinatesOutOfBounds() throws Exception
  {
    List<String> errors = validate(HEADER, //
        "180.1 47.6 589.3 100 200 DJI_0001.JPG", //
        "-180.1 47.6 589.3 100 200 DJI_0001.JPG", //
        "-92.5 90.1 589.3 100 200 DJI_0001.JPG", //
        "-92.5 -90.1 589.3 100 200 DJI_0001.JPG");

    Assert.assertEquals(List.of( //
        "Line [2] contains a longitude which is out of bounds. Longitude must be between -180 and 180.", //
        "Line [3] contains a longitude which is out of bounds. Longitude must be between -180 and 180.", //
        "Line [4] contains a latitude which is out of bounds. Latitude must be between -90 and 90.", //
        "Line [5] contains a latitude which is out of bounds. Latitude must be between -90 and 90."), errors);
  }

  @Test
  public void testCoordinateBoundsAreInclusive() throws Exception
  {
    List<String> errors = validate(HEADER, //
        "180 90 589.3 100 200 DJI_0001.JPG", //
        "-180 -90 589.3 100 200 DJI_0001.JPG");

    Assert.assertEquals(List.of(), errors);
  }

  @Test
  public void testUnknownImage() throws Exception
  {
    List<String> errors = validate(HEADER, "-92.5 47.6 589.3 100 200 DJI_0009.JPG");

    Assert.assertEquals(List.of("Line [2] references an image which does not exist. Image names must match exactly and are case sensitive."), errors);
  }

  @Test
  public void testImageNamesAreCaseSensitive() throws Exception
  {
    List<String> errors = validate(HEADER, "-92.5 47.6 589.3 100 200 dji_0001.jpg");

    Assert.assertEquals(List.of("Line [2] references an image which does not exist. Image names must match exactly and are case sensitive."), errors);
  }

  @Test
  public void testAllErrorsAreReported() throws Exception
  {
    List<String> errors = validate("WGS84", //
        "-92.5 47.6 589.3 100 200 DJI_0001.JPG", //
        "west 95 589.3 100 200 other.jpg");

    Assert.assertEquals(List.of( //
        "First line must be 'EPSG:4326'", //
        "Line [3] contains a non-numeric longitude.", //
        "Line [3] contains a latitude which is out of bounds. Latitude must be between -90 and 90.", //
        "Line [3] references an image which does not exist. Image names must match exactly and are case sensitive."), errors);
  }

  @Test
  public void testMissingFile() throws Exception
  {
    ApplicationFileResource missing = new FileResource(new File(temp.getRoot(), Product.GCP_FILE));

    try
    {
      new ODMGroundControlPointFileValidator(FileFormat.ODM, missing, IMAGES).validate();

      Assert.fail("Expected a GroundControlPointFileInvalidFormatException");
    }
    catch (GroundControlPointFileInvalidFormatException e)
    {
      // Expected
    }
  }

  /*
   * Helpers
   */

  private List<String> validate(String... lines) throws IOException
  {
    GroundControlPointValidationResults results = new ODMGroundControlPointFileValidator(FileFormat.ODM, gcpFile(lines), IMAGES).validate();

    Assert.assertEquals(!results.getErrors().isEmpty(), results.hasErrors());

    return results.getErrors();
  }

  private ApplicationFileResource gcpFile(String... lines) throws IOException
  {
    File file = new File(temp.newFolder(), Product.GCP_FILE);

    Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));

    return new FileResource(file);
  }
}
