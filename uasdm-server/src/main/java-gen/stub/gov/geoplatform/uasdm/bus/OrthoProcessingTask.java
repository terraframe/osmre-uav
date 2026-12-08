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
package gov.geoplatform.uasdm.bus;

import java.util.stream.Collectors;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.runwaysdk.dataaccess.transaction.Transaction;
import com.runwaysdk.query.OIterator;
import com.runwaysdk.query.QueryFactory;
import com.runwaysdk.resource.ApplicationFileResource;

import gov.geoplatform.uasdm.AppProperties;
import gov.geoplatform.uasdm.command.GenerateMetadataCommand;
import gov.geoplatform.uasdm.command.ReIndexStacItemCommand;
import gov.geoplatform.uasdm.facade.RemoteFileFacade;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.graph.UasComponent;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.ImageryComponent;
import gov.geoplatform.uasdm.odm.ODMStatus;
import gov.geoplatform.uasdm.processing.ArtifactProcessorFactory;
import gov.geoplatform.uasdm.processing.CogTifProcessor;
import gov.geoplatform.uasdm.processing.ODMZipPostProcessor;
import gov.geoplatform.uasdm.processing.S3FileUpload;
import gov.geoplatform.uasdm.processing.StatusMonitorIF;
import gov.geoplatform.uasdm.processing.WorkflowTaskMonitor;
import net.geoprism.spring.core.ApplicationContextHolder;

public class OrthoProcessingTask extends OrthoProcessingTaskBase
{
  private static final long serialVersionUID = -90821820;

  private static Logger     logger           = LoggerFactory.getLogger(OrthoProcessingTask.class);

  public OrthoProcessingTask()
  {
    super();
  }

  public String getImageryComponentOid()
  {
    return this.getComponent();
  }

  @Override
  public JSONObject toJSON()
  {
    JSONObject obj = super.toJSON();

    return obj;
  }

  public void initiate(ApplicationFileResource infile)
  {
    UasComponent component = UasComponent.get(this.getComponent());

    Product product = createProduct(infile, component);

    process(infile, component, product);
  }

  @Transaction
  private void process(ApplicationFileResource infile, UasComponent component, Product product)
  {
    // In the case of a DEM upload, this will be either dem/dsm or dem/dtm.
    // Otherwise it's just the folder we're uploading to
    final String targetWithPathing = this.getUploadTarget();

    // A lot of components weren't built to handle dem/dsm or dem/dtm so we
    // strip that out here to allow legacy code to work justfine
    final String uploadTarget = getConvertedUploadTarget(targetWithPathing);

    final StatusMonitorIF monitor = new WorkflowTaskMonitor(this);

    final ArtifactProcessorFactory factory = getProcessorFactory();

    if (uploadTarget.equals(ImageryComponent.ORTHO) && this.getProcessOrtho())
    {
      if (factory.isGeoreferencedArchive(infile))
      {
        S3FileUpload georeference = factory.georeferenceArchive(ImageryComponent.ORTHO + "/" + "gdal_orthophoto.tif", product, component, monitor);
        georeference.addDownstream(factory.cogTif(ImageryComponent.ORTHO + "/" + "gdal_orthophoto" + CogTifProcessor.COG_EXTENSION, product, component, new WorkflowTaskMonitor(this)));
        georeference.addDownstream(factory.png(ImageryComponent.ORTHO + "/" + "gdal_orthophoto" + ".png", product, component, new WorkflowTaskMonitor(this)));
        georeference.process(infile);
      }
      else
      {
        if (!factory.isValidCog(infile))
        {
          factory.cogTif(ImageryComponent.ORTHO + "/" + infile.getBaseName() + CogTifProcessor.COG_EXTENSION, product, component, monitor).process(infile);
        }

        factory.png(ImageryComponent.ORTHO + "/" + infile.getBaseName() + ".png", product, component, monitor).process(infile);
      }
    }

    if (uploadTarget.equals(ImageryComponent.DEM) && this.getProcessDem())
    {
      final boolean isDtm = targetWithPathing.equals(ImageryComponent.DEM + "/dtm");
      final String finalName = ODMZipPostProcessor.DEM_GDAL + ( isDtm ? "/dtm" : "/dsm" ) + CogTifProcessor.COG_EXTENSION;

      if (factory.isGeoreferencedArchive(infile))
      {
        S3FileUpload cog = factory.cogTif(ImageryComponent.DEM + "/" + "gdal_dem" + CogTifProcessor.COG_EXTENSION, product, component, new WorkflowTaskMonitor(this));
        cog.addDownstream(factory.hillshade(finalName, product, component, new WorkflowTaskMonitor(this)));

        S3FileUpload georeference = factory.georeferenceArchive(ImageryComponent.DEM + "/" + "gdal_dem.tif", product, component, monitor);
        georeference.addDownstream(cog);
        georeference.process(infile);
      }
      else if (!factory.isValidCog(infile))
      {
        S3FileUpload cog = factory.cogTif(ImageryComponent.DEM + ( isDtm ? "/dtm" : "/dsm" ) + CogTifProcessor.COG_EXTENSION, product, component, monitor);
        cog.addDownstream(factory.hillshade(finalName, product, component, new WorkflowTaskMonitor(this)));
        cog.process(infile);
      }
      else
      {
        factory.hillshade(finalName, product, component, new WorkflowTaskMonitor(this)).process(infile);
      }
    }

    if (uploadTarget.equals(ImageryComponent.PTCLOUD) && this.getProcessPtcloud() && factory.isPotreeEnabled())
    {
      factory.potreeConverter(ODMZipPostProcessor.POTREE, product, component, new WorkflowTaskMonitor(this)).process(infile);
    }

    if (product.getPublished())
    {
      for (DocumentIF mappable : product.getMappableDocuments())
      {
        RemoteFileFacade.copyObject(mappable.getS3location(), AppProperties.getBucketName(), mappable.getS3location(), AppProperties.getPublicBucketName());
      }
    }

    product.updateBoundingBox(true);

    if (!component.isPrivate())
    {
      new ReIndexStacItemCommand(product).doIt();
    }

    new GenerateMetadataCommand(component, product, product.getMetadata().orElseThrow()).doIt();

    this.appLock();
    this.setStatus(ODMStatus.COMPLETED.getLabel());
    this.setMessage("Artifact has been processed");
    this.apply();
  }

  @Transaction
  private Product createProduct(ApplicationFileResource infile, UasComponent component)
  {
    // In the case of a DEM upload, this will be either dem/dsm or dem/dtm.
    // Otherwise it's just the folder we're uploading to
    final String targetWithPathing = this.getUploadTarget();

    // A lot of components weren't built to handle dem/dsm or dem/dtm so we
    // strip that out here to allow legacy code to work justfine
    final String uploadTarget = getConvertedUploadTarget(targetWithPathing);

    Product product = (Product) component.createProductIfNotExist(this.getProductName());

    // Add a ProductHasDocument relationship to the uploaded file so it appears
    // in the artifact list
    product.addDocuments(component.getDocuments().stream().filter(doc -> {
      return doc.getS3location().contains("/" + product.getProductName() + "/" + uploadTarget + "/" + infile.getName());
    }).collect(Collectors.toList()));

    return product;
  }

  private static ArtifactProcessorFactory getProcessorFactory()
  {
    return ApplicationContextHolder.getBean(ArtifactProcessorFactory.class);
  }

  private String getConvertedUploadTarget(final String targetWithPathing)
  {
    final String uploadTarget = targetWithPathing.startsWith(ImageryComponent.DEM) ? ImageryComponent.DEM : targetWithPathing;
    return uploadTarget;
  }

  public static OrthoProcessingTask getByUploadId(String uploadId)
  {
    OrthoProcessingTaskQuery query = new OrthoProcessingTaskQuery(new QueryFactory());
    query.WHERE(query.getUploadId().EQ(uploadId));

    try (OIterator<? extends OrthoProcessingTask> iterator = query.getIterator())
    {
      if (iterator.hasNext())
      {
        return iterator.next();
      }
    }

    return null;
  }

}
