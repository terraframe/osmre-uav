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
package gov.geoplatform.uasdm.config;

import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import gov.geoplatform.uasdm.facade.IndexFacade;
import gov.geoplatform.uasdm.processing.report.CollectionReportFacade;

@Component
public class IndexContextListener
{
  private final AtomicBoolean started = new AtomicBoolean(false);

  @EventListener
  public void onStartup(ContextRefreshedEvent event)
  {
    // ContextRefreshedEvent can fire more than once (e.g. child contexts), only
    // start the index a single time
    if (this.started.compareAndSet(false, true))
    {
      IndexFacade.startup();
    }
  }

  @EventListener
  public void onShutdown(ContextClosedEvent event)
  {
    if (this.started.compareAndSet(true, false))
    {
      IndexFacade.shutdown();
      CollectionReportFacade.shutdown();
    }
  }
}
