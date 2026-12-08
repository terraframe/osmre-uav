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
package gov.geoplatform.uasdm.odm;

import java.util.HashSet;
import java.util.Set;

import com.runwaysdk.resource.ArchiveFileResource;

public class ODMProcessingPayload implements AutoCloseable
{
  private ArchiveFileResource archive;

  private Set<String>         imageNames = new HashSet<String>();

  private String              geoLocationFile;

  private String              groundControlPointFile;

  protected double            colSizeMb;

  public ODMProcessingPayload(ArchiveFileResource archive)
  {
    this.archive = archive;
  }

  public void setGeoLocationFile(String geoLocationFile)
  {
    this.geoLocationFile = geoLocationFile;
  }

  public String getGeoLocationFile()
  {
    return geoLocationFile;
  }

  public String getGroundControlPointFile()
  {
    return groundControlPointFile;
  }

  public void setGroundControlPointFile(String groundControlPointFile)
  {
    this.groundControlPointFile = groundControlPointFile;
  }

  public ArchiveFileResource getArchive()
  {
    return archive;
  }

  public void addImage(String filename, double sizeMb)
  {
    imageNames.add(filename);
    colSizeMb += sizeMb;
  }

  public int getRawCount()
  {
    return imageNames.size();
  }

  public Set<String> getImageNames()
  {
    return imageNames;
  }

  public void setColSizeMb(int colSizeMb)
  {
    this.colSizeMb = colSizeMb;
  }

  public double getColSizeMb()
  {
    return colSizeMb;
  }

  public void close()
  {
    this.archive.close();
  }
}
