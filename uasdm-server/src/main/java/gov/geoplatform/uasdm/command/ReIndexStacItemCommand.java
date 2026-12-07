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
package gov.geoplatform.uasdm.command;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.runwaysdk.build.domain.CogTiffPatcher;
import com.runwaysdk.dataaccess.Command;

import gov.geoplatform.uasdm.facade.IndexFacade;
import gov.geoplatform.uasdm.model.ComponentFacade;
import gov.geoplatform.uasdm.model.ProductIF;

public class ReIndexStacItemCommand implements Command
{
  private static final Logger logger = LoggerFactory.getLogger(ReIndexStacItemCommand.class);

  private ProductIF           product;

  public ReIndexStacItemCommand(ProductIF product)
  {
    this.product = product;
  }

  @Override
  public void doIt()
  {
    try
    {
      IndexFacade.createStacItems(this.product);
    }
    catch (RuntimeException e)
    {
      logger.error("Error indexing stac item", e);

      throw e;
    }
  }

  @Override
  public void undoIt()
  {
    try
    {
      ProductIF original = ComponentFacade.getProduct(this.product.getOid());

      IndexFacade.createStacItems(original);
    }
    catch (RuntimeException e)
    {
      logger.error("Error indexing stac item", e);

      throw e;
    }

  }

  @Override
  public void doFinally()
  {
  }

  @Override
  public String doItString()
  {
    return "";
  }

  @Override
  public String undoItString()
  {
    return "";
  }

  @Override
  public boolean isUndoable()
  {
    return false;
  }

}
