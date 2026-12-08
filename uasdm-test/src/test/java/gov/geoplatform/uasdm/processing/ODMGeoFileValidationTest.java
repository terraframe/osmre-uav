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

import java.io.File;
import java.io.IOException;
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

import com.runwaysdk.resource.ApplicationFileResource;
import com.runwaysdk.resource.FileResource;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationFileInvalidFormatException;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationFileValidator;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationValidationMessage;
import gov.geoplatform.uasdm.processing.geolocation.GeoLocationValidationResults;
import gov.geoplatform.uasdm.processing.geolocation.ODMGeoLocationFileValidator;
import gov.geoplatform.uasdm.processing.geolocation.ValidationErrorType;

public class ODMGeoFileValidationTest extends AbstractSpringTest
{
  private static final String HEADER = "EPSG:4326";

  private static final Set<String> IMAGES = new HashSet<>(Arrays.asList("DSC00001.jpg", "DSC00002.jpg", "DSC00003.jpg"));

  @Rule
  public TemporaryFolder tempFolder = new TemporaryFolder();

  @Test
  public void testValidFile() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -092.5672988 47.6537057 0589.32", //
        "DSC00002.jpg -092.5672988 47.6537057 0589.32", //
        "DSC00003.jpg -092.5672988 47.6537057 0589.32");

    assertClean(results);
  }

  @Test
  public void testValidFileMixedWhitespace() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg\t-092.5672988   47.6537057\t0589.32", //
        "DSC00002.jpg   -092.5672988  47.6537057\t0589.32", //
        "DSC00003.jpg \t -092.5672988 \t 47.6537057 0589.32");

    assertClean(results);
  }

  @Test
  public void testValidFileAllOptionalColumns() throws IOException
  {
    // image lon lat alt omega phi kappa horz_accuracy vert_accuracy extras
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -92.5 47.6 589.32 1.0 2.0 3.0 0.5 0.7 extras-are-ignored", //
        "DSC00002.jpg -92.5 47.6 589.32 1.0 2.0 3.0 0.5 0.7", //
        "DSC00003.jpg -92.5 47.6");

    assertClean(results);
  }

  @Test
  public void testHeaderWithSurroundingWhitespace() throws IOException
  {
    GeoLocationValidationResults results = validate("  EPSG:4326  ", //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32");

    assertClean(results);
  }

  @Test
  public void testImageNamesAreCaseInsensitive() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "dsc00001.JPG -92.5 47.6 589.32", //
        "Dsc00002.Jpg -92.5 47.6 589.32", //
        "DSC00003.JPG -92.5 47.6 589.32");

    assertClean(results);
  }

  @Test
  public void testCoordinateBoundariesAreInclusive() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg 180 90 0", //
        "DSC00002.jpg -180 -90 0", //
        "DSC00003.jpg 0 0 0");

    assertClean(results);
  }

  @Test
  public void testMissingSrsHeader() throws IOException
  {
    GeoLocationValidationResults results = validate( //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32");

    Assert.assertTrue(results.hasErrors());
    assertTypes(results.getErrors(), ValidationErrorType.INVALID_SRS);

    // The first line is consumed as the header, so its image is never
    // referenced
    assertTypes(results.getWarnings(), ValidationErrorType.IMAGE_NOT_REFERENCED);
    Assert.assertTrue(results.getWarnings().get(0).getMessage().contains("DSC00001.jpg"));
  }

  @Test
  public void testWrongSrsHeader() throws IOException
  {
    GeoLocationValidationResults results = validate("EPSG:3857", //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32");

    assertTypes(results.getErrors(), ValidationErrorType.INVALID_SRS);
    Assert.assertFalse(results.hasWarnings());
  }

  @Test
  public void testMissingValues() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5", //
        "DSC00003.jpg -92.5 47.6 589.32");

    assertTypes(results.getErrors(), ValidationErrorType.MISSING_VALUES);
    Assert.assertEquals(ValidationErrorType.MISSING_VALUES.format(3, 3), results.getErrors().get(0).getMessage());
    Assert.assertFalse(results.hasWarnings());
  }

  @Test
  public void testLongitudeOutOfBounds() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -0192.5672988 47.6537057 0589.32", //
        "DSC00002.jpg 180.0001 47.6537057 0589.32", //
        "DSC00003.jpg -92.5672988 47.6537057 0589.32");

    assertTypes(results.getErrors(), ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS, ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS);
    Assert.assertEquals(ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS.format(2), results.getErrors().get(0).getMessage());
    Assert.assertEquals(ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS.format(3), results.getErrors().get(1).getMessage());
  }

  @Test
  public void testLatitudeOutOfBounds() throws IOException
  {
    // Lat and lon swapped on the first row: lon is in range, lat is not
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg 47.6537057 -092.5672988 0589.32", //
        "DSC00002.jpg -92.5672988 90.0001 0589.32", //
        "DSC00003.jpg -92.5672988 47.6537057 0589.32");

    assertTypes(results.getErrors(), ValidationErrorType.LATITUDE_OUT_OF_BOUNDS, ValidationErrorType.LATITUDE_OUT_OF_BOUNDS);
    Assert.assertEquals(ValidationErrorType.LATITUDE_OUT_OF_BOUNDS.format(2), results.getErrors().get(0).getMessage());
    Assert.assertEquals(ValidationErrorType.LATITUDE_OUT_OF_BOUNDS.format(3), results.getErrors().get(1).getMessage());
  }

  @Test
  public void testNonNumericLongitude() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg abc 47.6 589.32", //
        "DSC00002.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32");

    assertTypes(results.getErrors(), ValidationErrorType.NON_NUMERIC_LONGITUDE);
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_LONGITUDE.format(2), results.getErrors().get(0).getMessage());
  }

  @Test
  public void testNonNumericLatitude() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5 N47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32");

    assertTypes(results.getErrors(), ValidationErrorType.NON_NUMERIC_LATITUDE);
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_LATITUDE.format(3), results.getErrors().get(0).getMessage());
  }

  @Test
  public void testNonNumericOptionalValues() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -92.5 47.6 589.32m", //
        "DSC00002.jpg -92.5 47.6 589.32 1.0 2.0 3.0 0.5 high", //
        "DSC00003.jpg -92.5 47.6 589.32 1.0 2.0 3.0 0.5 0.7 not-validated");

    assertTypes(results.getErrors(), ValidationErrorType.NON_NUMERIC_VALUE, ValidationErrorType.NON_NUMERIC_VALUE);
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_VALUE.format(2), results.getErrors().get(0).getMessage());
    Assert.assertEquals(ValidationErrorType.NON_NUMERIC_VALUE.format(3), results.getErrors().get(1).getMessage());
  }

  @Test
  public void testImageNotFoundIsWarning() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32", //
        "DSC00004.jpg -92.5 47.6 589.32");

    Assert.assertFalse(results.hasErrors());
    assertTypes(results.getWarnings(), ValidationErrorType.IMAGE_NOT_FOUND);
    Assert.assertEquals(ValidationErrorType.IMAGE_NOT_FOUND.format(5, "DSC00004.jpg"), results.getWarnings().get(0).getMessage());
  }

  @Test
  public void testImageNotReferencedIsWarning() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "dsc00001.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg -92.5 47.6 589.32");

    Assert.assertFalse(results.hasErrors());
    assertTypes(results.getWarnings(), ValidationErrorType.IMAGE_NOT_REFERENCED);

    // The message uses the image's name as it appears in the collection
    Assert.assertEquals(ValidationErrorType.IMAGE_NOT_REFERENCED.format("DSC00002.jpg"), results.getWarnings().get(0).getMessage());
  }

  @Test
  public void testHeaderOnly() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER);

    Assert.assertFalse(results.hasErrors());
    Assert.assertEquals(IMAGES.size(), results.getWarnings().size());
    Assert.assertTrue(results.getWarnings().stream().allMatch(w -> w.getType() == ValidationErrorType.IMAGE_NOT_REFERENCED));
  }

  @Test
  public void testMultipleProblemsAreAllReported() throws IOException
  {
    GeoLocationValidationResults results = validate(HEADER, //
        "DSC00001.jpg 200 47.6 589.32", //
        "DSC00002.jpg -92.5 -95 589.32", //
        "DSC00005.jpg -92.5 47.6 alt");

    assertTypes(results.getErrors(), ValidationErrorType.LONGITUDE_OUT_OF_BOUNDS, ValidationErrorType.LATITUDE_OUT_OF_BOUNDS, ValidationErrorType.NON_NUMERIC_VALUE);
    Assert.assertTrue(results.hasType(ValidationErrorType.IMAGE_NOT_FOUND));
    Assert.assertTrue(results.hasType(ValidationErrorType.IMAGE_NOT_REFERENCED));
    Assert.assertEquals(2, results.getWarnings().size());
  }

  @Test
  public void testStaticValidateDispatchesToOdmValidator() throws IOException
  {
    ApplicationFileResource resource = write(HEADER, //
        "DSC00001.jpg -92.5 47.6 589.32", //
        "DSC00002.jpg -92.5 47.6 589.32", //
        "DSC00003.jpg 47.6 -92.5 589.32");

    GeoLocationValidationResults results = GeoLocationFileValidator.validate(FileFormat.ODM, resource, IMAGES);

    assertTypes(results.getErrors(), ValidationErrorType.LATITUDE_OUT_OF_BOUNDS);
  }

  @Test(expected = GeoLocationFileInvalidFormatException.class)
  public void testUnreadableFile()
  {
    File missing = new File(tempFolder.getRoot(), "does-not-exist.txt");

    new ODMGeoLocationFileValidator(FileFormat.ODM, new FileResource(missing), IMAGES).validate();
  }

  private GeoLocationValidationResults validate(String... lines) throws IOException
  {
    return new ODMGeoLocationFileValidator(FileFormat.ODM, write(lines), IMAGES).validate();
  }

  private ApplicationFileResource write(String... lines) throws IOException
  {
    File file = tempFolder.newFile();

    Files.write(file.toPath(), String.join("\n", lines).getBytes(StandardCharsets.UTF_8));

    return new FileResource(file);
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
