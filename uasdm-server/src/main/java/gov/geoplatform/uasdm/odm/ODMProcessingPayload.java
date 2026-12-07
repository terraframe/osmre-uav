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
