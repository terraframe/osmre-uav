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
package gov.geoplatform.uasdm.test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import gov.geoplatform.uasdm.facade.CollectionReportFacade;
import gov.geoplatform.uasdm.processing.report.CollectionReportTask;
import gov.geoplatform.uasdm.processing.report.CollectionReportTask.Type;

/**
 * Saving or changing components queues {@link CollectionReportTask}s which
 * update the collection report on a background thread. Tests which check the
 * report, or which set values the background tasks could overwrite, wait for
 * the queue to drain first.
 */
public class CollectionReportQueue
{
  private CollectionReportQueue()
  {
  }

  /**
   * Waits until the report tasks queued so far have run. The processor runs
   * tasks in order on a single thread, so once a marker task runs every task
   * queued before it has finished.
   */
  public static void drain()
  {
    CountDownLatch latch = new CountDownLatch(1);

    CollectionReportFacade.process(new CollectionReportTask(Type.UPDATE)
    {
      @Override
      public void run()
      {
        latch.countDown();
      }
    });

    try
    {
      if (!latch.await(30, TimeUnit.SECONDS))
      {
        throw new IllegalStateException("The collection report queue did not drain");
      }
    }
    catch (InterruptedException e)
    {
      Thread.currentThread().interrupt();

      throw new RuntimeException(e);
    }
  }
}
