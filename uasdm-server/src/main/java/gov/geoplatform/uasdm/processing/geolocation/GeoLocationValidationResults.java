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

import java.util.ArrayList;
import java.util.List;

public class GeoLocationValidationResults
{
  private List<GeoLocationValidationMessage> errors   = new ArrayList<GeoLocationValidationMessage>();

  private List<GeoLocationValidationMessage> warnings = new ArrayList<GeoLocationValidationMessage>();

  public GeoLocationValidationResults()
  {

  }

  /**
   * Records a problem of the given type. The message is built from the type's
   * template and the arguments, and it goes into the errors or the warnings
   * depending on the type's severity.
   */
  public void add(ValidationErrorType type, Object... args)
  {
    GeoLocationValidationMessage message = new GeoLocationValidationMessage(type, type.format(args));

    if (type.isError())
    {
      this.errors.add(message);
    }
    else
    {
      this.warnings.add(message);
    }
  }

  public boolean hasErrors()
  {
    return errors.size() > 0;
  }

  public List<GeoLocationValidationMessage> getErrors()
  {
    return errors;
  }

  public void setErrors(List<GeoLocationValidationMessage> errors)
  {
    this.errors = errors;
  }

  public boolean hasWarnings()
  {
    return warnings.size() > 0;
  }

  public List<GeoLocationValidationMessage> getWarnings()
  {
    return warnings;
  }

  public void setWarnings(List<GeoLocationValidationMessage> warnings)
  {
    this.warnings = warnings;
  }

  public boolean hasType(ValidationErrorType type)
  {
    return this.errors.stream().anyMatch(m -> m.getType() == type) || this.warnings.stream().anyMatch(m -> m.getType() == type);
  }
}
