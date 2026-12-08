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
package gov.geoplatform.uasdm.processing.geolocation;

/**
 * The errors and warnings that can be reported while validating a geo location
 * file. Each type carries its severity and a message template that is filled in
 * with {@link String#format(String, Object...)}.
 */
public enum ValidationErrorType {
  /**
   * The first line of the file is not the expected SRS. No arguments.
   */
  INVALID_SRS(Severity.ERROR, "First line must be 'EPSG:4326'"),

  /**
   * A line has fewer values than the format requires. Arguments: line number,
   * minimum number of values.
   */
  MISSING_VALUES(Severity.ERROR, "Line [%d] must contain at least %d values."),

  /**
   * The longitude is outside -180..180. Arguments: line number.
   */
  LONGITUDE_OUT_OF_BOUNDS(Severity.ERROR, "Line [%d] contains a longitude which is out of bounds. Longitude must be between -180 and 180."),

  /**
   * The longitude is not a number. Arguments: line number.
   */
  NON_NUMERIC_LONGITUDE(Severity.ERROR, "Line [%d] contains a non-numeric longitude."),

  /**
   * The latitude is outside -90..90. Arguments: line number.
   */
  LATITUDE_OUT_OF_BOUNDS(Severity.ERROR, "Line [%d] contains a latitude which is out of bounds. Latitude must be between -90 and 90."),

  /**
   * The latitude is not a number. Arguments: line number.
   */
  NON_NUMERIC_LATITUDE(Severity.ERROR, "Line [%d] contains a non-numeric latitude."),

  /**
   * Another value that must be numeric (altitude, angles, accuracy) is not.
   * Arguments: line number.
   */
  NON_NUMERIC_VALUE(Severity.ERROR, "Line [%d] contains a non-numeric value."),

  /**
   * The file references an image that is not in the collection. Arguments:
   * line number, image name.
   */
  IMAGE_NOT_FOUND(Severity.WARNING, "Line [%d] references an image [%s] which does not exist in the collection. Image names are not case sensitive."),

  /**
   * An image in the collection is not referenced by the file. Arguments: image
   * name.
   */
  IMAGE_NOT_REFERENCED(Severity.WARNING, "The geo location file did not include a reference to %s (an image in your collection). Open Drone Map can try to georeference those images but it is not guaranteed to work.");

  public enum Severity {
    ERROR, WARNING
  }

  private final Severity severity;

  private final String template;

  private ValidationErrorType(Severity severity, String template)
  {
    this.severity = severity;
    this.template = template;
  }

  public Severity getSeverity()
  {
    return severity;
  }

  public boolean isError()
  {
    return this.severity == Severity.ERROR;
  }

  public boolean isWarning()
  {
    return this.severity == Severity.WARNING;
  }

  public String getTemplate()
  {
    return template;
  }

  /**
   * Builds the user-facing message for this type.
   */
  public String format(Object... args)
  {
    return String.format(this.template, args);
  }
}
