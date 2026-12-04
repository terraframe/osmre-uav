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

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

import com.runwaysdk.resource.ApplicationFileResource;

import gov.geoplatform.uasdm.odm.ODMProcessConfiguration.FileFormat;

/**
 * 
 * reference:
 * https://github.com/OpenDroneMap/ODM/blob/c2ab760dd93822e50f4d2b15c1da2170a877ee93/opendm/geo.py#L7
 * 
 * @author rrowlands
 *
 */
public class ODMGeoLocationFileValidator extends GeoLocationFileValidator
{

  public ODMGeoLocationFileValidator(FileFormat geoLocationFormat, ApplicationFileResource geoLocationFile, Set<String> imageNames)
  {
    super(geoLocationFormat, geoLocationFile, imageNames);
  }
  
  @Override
  public GeoLocationValidationResults validate()
  {
    GeoLocationValidationResults results = new GeoLocationValidationResults();
    
    Set<String> geoLocFilenames = new HashSet<String>();
    
    // Step 1. Read the file, validate each line.
    try (BufferedReader br = new BufferedReader(new InputStreamReader(this.geoLocationFile.openNewStream())))
    {
      int num = 1;
      String line;
      while ((line = br.readLine()) != null) {
        if (num == 1)
        {
          if (!line.strip().equals("EPSG:4326"))
          {
            results.addError("First line must be 'EPSG:4326'");
          }
        }
        else
        {
          String[] vals = line.split("\\s+");
          
          if (vals.length < 3)
          {
            results.addError("Line [" + num + "] must contain at least three values.");
          }
          
          for (int i = 0; i < vals.length; ++i)
          {
            switch(i)
            {
              case 0:
                String lowercaseName = vals[i].toLowerCase();
                if (!imageNames.containsKey(lowercaseName))
                {
                  results.addWarning("Line [" + num + "] references an image [" + vals[i] + "] which does not exist. Image names are not case sensitive.");
                }
                geoLocFilenames.add(lowercaseName);
                break;
              case 1:
                try
                {
                  BigDecimal longitude = new BigDecimal(vals[i]);
                  if (longitude.compareTo(new BigDecimal(180)) > 0 || longitude.compareTo(new BigDecimal(-180)) < 0)
                  {
                    results.addError("Line [" + num + "] contains a longitude which is out of bounds. Longitude must be between -180 and 180.");
                  }
                }
                catch (Throwable t)
                {
                  results.addError("Line [" + num + "] contains a non-numeric longitude.");
                }
                break;
              case 2:
                try
                {
                  BigDecimal latitude = new BigDecimal(vals[i]);
                  if (latitude.compareTo(new BigDecimal(90)) > 0 || latitude.compareTo(new BigDecimal(-90)) < 0)
                  {
                    results.addError("Line [" + num + "] contains a latitude which is out of bounds. Latitude must be between -90 and 90.");
                  }
                }
                catch (Throwable t)
                {
                  results.addError("Line [" + num + "] contains a non-numeric latitude.");
                }
                break;
              case 3: case 4: case 5: case 6: case 7: case 8:
                try
                {
                  new BigDecimal(vals[i]);
                }
                catch (Throwable t)
                {
                  results.addError("Line [" + num + "] contains a non-numeric value.");
                }
                break;
              default:
                break;
            }
          }
        }
        
        num++;
      }
    }
    catch (GeoLocationFileInvalidFormatException e)
    {
      throw e;
    }
    catch (Throwable t)
    {
      throw new GeoLocationFileInvalidFormatException(t.getMessage(), t);
    }
    
    // Step 2. Check for images in the collection which aren't in the geo
    // location file. This is a hard error, since it wouldn't have coordinates.
    for (String lowerName : imageNames.keySet())
    {
      if (!geoLocFilenames.contains(lowerName))
      {
        results.addWarning("The geo location file did not include a reference to " + imageNames.get(lowerName) + " (an image in your collection). Open Drone Map can try to georeference those images but it is not guaranteed to work.");
      }
    }

    
    return results;
  }
  
}