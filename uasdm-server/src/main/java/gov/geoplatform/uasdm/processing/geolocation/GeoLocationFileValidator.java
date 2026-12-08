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

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

import com.runwaysdk.resource.ApplicationFileResource;

import gov.geoplatform.uasdm.bus.AbstractUploadTask;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask;
import gov.geoplatform.uasdm.bus.WorkflowTask;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.bus.AbstractWorkflowTask.TaskActionType;
import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;

/**
 * 
 * @author rrowlands
 *
 */
abstract public class GeoLocationFileValidator
{
  protected FileFormat              geoLocationFormat;

  protected ApplicationFileResource geoLocationFile;

  protected Map<String, String>     imageNames = new HashMap<String, String>();

  public GeoLocationFileValidator(FileFormat geoLocationFormat, ApplicationFileResource geoLocationFile, Set<String> imageNames)
  {
    this.geoLocationFormat = geoLocationFormat;
    this.geoLocationFile = geoLocationFile;

    this.imageNames = imageNames.stream().collect(Collectors.toMap(name -> name.toLowerCase(), name -> name));
  }

  abstract public GeoLocationValidationResults validate();

  public static Set<String> calculateImageNames(ApplicationFileResource archive)
  {
    Set<String> imageNames = new HashSet<String>();

    Queue<ApplicationFileResource> queue = new LinkedList<>();
    queue.add(archive);
    while (!queue.isEmpty())
    {
      var res = queue.poll();

      if (res.hasChildren())
      {
        for (var child : res.getChildrenFiles())
          queue.add(child);

        continue;
      }

      imageNames.add(res.getName());
    }

    return imageNames;
  }

  public static GeoLocationValidationResults validate(FileFormat geoLocationFormat, ApplicationFileResource geoLocationFile, Set<String> imageNames)
  {
    switch (geoLocationFormat)
    {
      case ODM:
        return new ODMGeoLocationFileValidator(geoLocationFormat, geoLocationFile, imageNames).validate();
      case RX1R2:
        return new RX1R2GeoLocationFileValidator(geoLocationFormat, geoLocationFile, imageNames).validate();
      default:
        throw new UnsupportedOperationException("Invalid format " + geoLocationFormat);
    }
  }

  public static void validate(FileFormat geoLocationFormat, ApplicationFileResource geoLocationFile, Set<String> imageNames, AbstractUploadTask task)
  {
    GeoLocationValidationResults results = validate(geoLocationFormat, geoLocationFile, imageNames);

    results.getWarnings().stream().forEach(w -> task.createAction(w.getMessage(), TaskActionType.WARNING));
    results.getErrors().stream().forEach(er -> task.createAction(er.getMessage(), TaskActionType.ERROR));

    if (results.hasErrors())
    {
      throw new GeoLocationFileInvalidFormatException("View messages for more information.");
    }

    ImageryComponent component = task.getImageryComponent();

    if (component instanceof Collection)
    {
      Collection collection = (Collection) component;
      collection.appLock();
      collection.setWarningsFromList(results.getWarnings().stream().map(GeoLocationValidationMessage::getType).distinct().collect(Collectors.toList()));
      collection.apply();
    }
  }

}
