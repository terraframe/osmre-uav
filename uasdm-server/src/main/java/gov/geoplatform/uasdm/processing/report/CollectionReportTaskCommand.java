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
package gov.geoplatform.uasdm.processing.report;

import com.runwaysdk.dataaccess.Command;

import gov.geoplatform.uasdm.facade.CollectionReportFacade;

public class CollectionReportTaskCommand implements Command
{
  private CollectionReportTask task;

  public CollectionReportTaskCommand(CollectionReportTask task)
  {
    this.task = task;
  }

  @Override
  public void doIt()
  {
    CollectionReportFacade.process(this.task);
  }

  @Override
  public void undoIt()
  {
    // Unable to undo it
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
