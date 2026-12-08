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
package gov.geoplatform.uasdm.processing;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.opencsv.exceptions.CsvValidationException;
import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.FileResource;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationFileInvalidFormatException;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationFileValidator;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationValidationMessage;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationValidationResults;
import gov.geoplatform.uasdm.processing.geolocation.ODMGeoLocationFileValidator;
import gov.geoplatform.uasdm.processing.geolocation.RX1R2GeoFileConverter;
import gov.geoplatform.uasdm.processing.geolocation.RX1R2GeoLocationFileValidator;
import gov.geoplatform.uasdm.processing.geolocation.ValidationErrorType;

public class RX1R2GeoFileConverterTest extends AbstractSpringTest
{
  private static final Set<String> IMAGES = new HashSet<>(Arrays.asList("DSC00001.jpg", "DSC00002.jpg", "DSC00003.jpg"));

  @Rule
  public TemporaryFolder tempFolder = new TemporaryFolder();

  /*
   * Converter
   */

  @Test
  public void testConvertFixture() throws URISyntaxException, CsvValidationException, IOException
  {
    File file = new File(this.getClass().getResource("/PIX4D.CSV").toURI());

    try (RX1R2GeoFileConverter converter = RX1R2GeoFileConverter.open(file))
    {
      List<String> lines = Files.readAllLines(converter.getOutput().toPath());

      // Header plus one line for every row of the CSV
      Assert.assertEquals(Files.readAllLines(file.toPath()).size() + 1, lines.size());
      Assert.assertEquals("EPSG:4326", lines.get(0));
      Assert.assertEquals("DSC00001.jpg\t-92.5672988\t47.6537057\t589.32", lines.get(1));
    }
  }

  @Test
  public void testConvertSwapsLatLonAndNormalizesNumbers() throws CsvValidationException, IOException
  {
    String csv = String.join("\n", //
        "DSC00001.jpg,47.6537057,-092.5672988,0589.32", //
        "DSC00002.jpg,-0.50,+010.0,1E+2");

    List<String> lines = convert(csv);

    Assert.assertEquals(Arrays.asList( //
        "EPSG:4326", //
        "DSC00001.jpg\t-92.5672988\t47.6537057\t589.32", //
        "DSC00002.jpg\t10.0\t-0.50\t100"), lines);
  }

  @Test
  public void testConvertDropsExtraColumns() throws CsvValidationException, IOException
  {
    List<String> lines = convert("DSC00001.jpg,47.6,-92.5,589.32,1.0,2.0,3.0");

    Assert.assertEquals(Arrays.asList("EPSG:4326", "DSC00001.jpg\t-92.5\t47.6\t589.32"), lines);
  }

  @Test
  public void testConvertSkipsShortRows() throws CsvValidationException, IOException
  {
    String csv = String.join("\n", //
        "DSC00001.jpg,47.6,-92.5,589.32", //
        "DSC00002.jpg,47.6,-92.5", //
        "", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    List<String> lines = convert(csv);

    Assert.assertEquals(Arrays.asList( //
        "EPSG:4326", //
        "DSC00001.jpg\t-92.5\t47.6\t589.32", //
        "DSC00003.jpg\t-92.5\t47.6\t589.32"), lines);
  }

  @Test
  public void testConvertQuotedValues() throws CsvValidationException, IOException
  {
    List<String> lines = convert("\"DSC 00001.jpg\",\"47.6\",\"-92.5\",\"589.32\"");

    Assert.assertEquals(Arrays.asList("EPSG:4326", "DSC 00001.jpg\t-92.5\t47.6\t589.32"), lines);
  }

  @Test
  public void testConvertEmptyInput() throws CsvValidationException, IOException
  {
    Assert.assertEquals(Arrays.asList("EPSG:4326"), convert(""));
  }

  @Test(expected = NumberFormatException.class)
  public void testConvertNonNumericValue() throws CsvValidationException, IOException
  {
    convert("DSC00001.jpg,N47.6,-92.5,589.32");
  }

  @Test
  public void testConvertOutputPassesOdmValidation() throws CsvValidationException, IOException
  {
    String csv = String.join("\n", //
        "DSC00001.jpg,47.6537057,-092.5672988,0589.32", //
        "DSC00002.jpg,47.6536865,-092.5673293,0589.45", //
        "DSC00003.jpg,47.6536407,-092.5673293,0589.92");

    try (RX1R2GeoFileConverter converter = RX1R2GeoFileConverter.open(stream(csv)))
    {
      GeoLocationValidationResults results = new ODMGeoLocationFileValidator(FileFormat.ODM, new FileResource(converter.getOutput()), IMAGES).validate();

      assertClean(results);
    }
  }

  @Test
  public void testCloseDeletesOutput() throws CsvValidationException, IOException
  {
    File output;

    try (RX1R2GeoFileConverter converter = RX1R2GeoFileConverter.open(stream("DSC00001.jpg,47.6,-92.5,589.32")))
    {
      output = converter.getOutput();

      Assert.assertTrue(output.exists());
    }

    Assert.assertFalse(output.exists());
  }

  @Test
  public void testCloseWithoutOutput()
  {
    // Closing before getOutput() is called must not fail
    RX1R2GeoFileConverter.open(stream("")).close();
  }

  /*
   * Validator
   */

  @Test
  public void testValidFile() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,47.6537057,-092.5672988,0589.32", //
        "DSC00002.jpg,47.6537057,-092.5672988,0589.32", //
        "DSC00003.jpg,47.6537057,-092.5672988,0589.32");

    assertClean(results);
  }

  @Test
  public void testValidFileWithSrsHeader() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        " epsg:4326 ", //
        "DSC00001.jpg,47.6537057,-092.5672988,0589.32", //
        "DSC00002.jpg,47.6537057,-092.5672988,0589.32", //
        "DSC00003.jpg,47.6537057,-092.5672988,0589.32");

    assertClean(results);
  }

  @Test
  public void testValidFileWithExtraColumns() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,47.6,-92.5,589.32,anything", //
        "DSC00002.jpg,47.6,-92.5,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    assertClean(results);
  }

  @Test
  public void testImageNamesAreCaseInsensitive() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "dsc00001.JPG,47.6,-92.5,589.32", //
        "Dsc00002.Jpg,47.6,-92.5,589.32", //
        "DSC00003.JPG,47.6,-92.5,589.32");

    assertClean(results);
  }

  @Test
  public void testCoordinateBoundariesAreInclusive() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,90,180,0", //
        "DSC00002.jpg,-90,-180,0", //
        "DSC00003.jpg,0,0,0");

    assertClean(results);
  }

  @Test
  public void testSrsHeaderOnlyAllowedOnFirstLine() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,47.6,-92.5,589.32", //
        "EPSG:4326", //
        "DSC00002.jpg,47.6,-92.5,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    assertTypes(results.getErrors(), ValidationErrorType.MISSING_VALUES);
    Assert.assertEquals(ValidationErrorType.MISSING_VALUES.format(2, 4), results.getErrors().get(0).getMessage());
  }

  @Test
  public void testMissingValues() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,47.6,-92.5,589.32", //
        "DSC00002.jpg,47.6,-92.5", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    assertTypes(results.getErrors(), ValidationErrorType.MISSING_VALUES);
    Assert.assertEquals(ValidationErrorType.MISSING_VALUES.format(2, 4), results.getErrors().get(0).getMessage());

    // A short row is not parsed, so its image counts as unreferenced
    assertTypes(results.getWarnings(), ValidationErrorType.IMAGE_NOT_REFERENCED);
    Assert.assertEquals(ValidationErrorType.IMAGE_NOT_REFERENCED.format("DSC00002.jpg"), results.getWarnings().get(0).getMessage());
  }

  @Test
  public void testLineNumbersCountSrsHeader() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "EPSG:4326", //
        "DSC00001.jpg,47.6,-92.5,589.32", //
        "DSC00002.jpg,47.6,-92.5", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    Assert.assertEquals(ValidationErrorType.MISSING_VALUES.format(3, 4), results.getErrors().get(0).getMessage());
  }

  @Test
  public void testLatitudeOutOfBounds() throws IOException
  {
    // Lat and lon swapped on the first row (ODM ordering)
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,-092.5672988,47.6537057,0589.32", //
        "DSC00002.jpg,90.0001,-92.5,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    assertTypes(results.getErrors(), ValidationErrorType.LATITUDE_OUT_OF_BOUNDS, ValidationErrorType.LATITUDE_OUT_OF_BOUNDS);
    Assert.assertEquals(ValidationErrorType.LATITUDE_OUT_OF_BOUNDS.format(1), results.getErrors().get(0).getMessage());
    Assert.assertEquals(ValidationErrorType.LATITUDE_OUT_OF_BOUNDS.format(2), results.getErrors().get(1).getMessage());
  }

  @Test
  public void testLongitudeOutOfBounds() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,47.6537057,-0192.5672988,0589.32", //
        "DSC00002.jpg,47.6,180.0001,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    assertTypes(results.getErrors(), ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS, ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS);
    Assert.assertEquals(ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS.format(1), results.getErrors().get(0).getMessage());
    Assert.assertEquals(ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS.format(2), results.getErrors().get(1).getMessage());
  }

  @Test
  public void testNonNumericValues() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,N47.6,-92.5,589.32", //
        "DSC00002.jpg,47.6,W92.5,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32m");

    assertTypes(results.getErrors(), ValidationErrorType.NON_NUMERIC_LATITUDE, ValidationErrorType.NON_NUMERIC_LONGITUDE, ValidationErrorType.NON_NUMERIC_VALUE);
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_LATITUDE.format(1), results.getErrors().get(0).getMessage());
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_LONGITUDE.format(2), results.getErrors().get(1).getMessage());
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_VALUE.format(3), results.getErrors().get(2).getMessage());
  }

  @Test
  public void testImageNotFoundIsWarning() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg,47.6,-92.5,589.32", //
        "DSC00002.jpg,47.6,-92.5,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32", //
        "DSC00004.jpg,47.6,-92.5,589.32");

    Assert.assertFalse(results.hasErrors());
    assertTypes(results.getWarnings(), ValidationErrorType.IMAGE_NOT_FOUND);
    Assert.assertEquals(ValidationErrorType.IMAGE_NOT_FOUND.format(4, "DSC00004.jpg"), results.getWarnings().get(0).getMessage());
  }

  @Test
  public void testImageNotReferencedIsWarning() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "dsc00001.jpg,47.6,-92.5,589.32", //
        "DSC00003.jpg,47.6,-92.5,589.32");

    Assert.assertFalse(results.hasErrors());
    assertTypes(results.getWarnings(), ValidationErrorType.IMAGE_NOT_REFERENCED);
    Assert.assertEquals(ValidationErrorType.IMAGE_NOT_REFERENCED.format("DSC00002.jpg"), results.getWarnings().get(0).getMessage());
  }

  @Test
  public void testEmptyFile() throws IOException
  {
    GeoLocationValidationResults results = validate("");

    Assert.assertFalse(results.hasErrors());
    Assert.assertEquals(IMAGES.size(), results.getWarnings().size());
    Assert.assertTrue(results.getWarnings().stream().allMatch(w -> w.getType() == ValidationErrorType.IMAGE_NOT_REFERENCED));
  }

  @Test
  public void testStaticValidateDispatchesToRx1r2Validator() throws IOException
  {
    ApplicationFileResource resource = write( //
        "DSC00001.jpg,47.6,-92.5,589.32", //
        "DSC00002.jpg,47.6,-92.5,589.32", //
        "DSC00003.jpg,-92.5,47.6,589.32");

    GeoLocationValidationResults results = GeoLocationFileValidator.validate(FileFormat.RX1R2, resource, IMAGES);

    assertTypes(results.getErrors(), ValidationErrorType.LATITUDE_OUT_OF_BOUNDS);
  }

  @Test(expected = GeoLocationFileInvalidFormatException.class)
  public void testUnreadableFile()
  {
    File missing = new File(tempFolder.getRoot(), "does-not-exist.csv");

    new RX1R2GeoLocationFileValidator(FileFormat.RX1R2, new FileResource(missing), IMAGES).validate();
  }

  /*
   * Helpers
   */

  private List<String> convert(String csv) throws CsvValidationException, IOException
  {
    try (RX1R2GeoFileConverter converter = RX1R2GeoFileConverter.open(stream(csv)))
    {
      return Files.readAllLines(converter.getOutput().toPath());
    }
  }

  private GeoLocationValidationResults validate(String... lines) throws IOException
  {
    return new RX1R2GeoLocationFileValidator(FileFormat.RX1R2, write(lines), IMAGES).validate();
  }

  private ApplicationFileResource write(String... lines) throws IOException
  {
    File file = tempFolder.newFile();

    Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));

    return new FileResource(file);
  }

  private static ByteArrayInputStream stream(String content)
  {
    return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
  }

  private void assertClean(GeoLocationValidationResults results)
  {
    Assert.assertFalse("Unexpected errors: " + results.getErrors(), results.hasErrors());
    Assert.assertFalse("Unexpected warnings: " + results.getWarnings(), results.hasWarnings());
  }

  private void assertTypes(List<GeoLocationValidationMessage> messages, ValidationErrorType... expected)
  {
    List<ValidationErrorType> actual = messages.stream().map(GeoLocationValidationMessage::getType).collect(Collectors.toList());

    Assert.assertEquals(Arrays.asList(expected), actual);
  }
}
