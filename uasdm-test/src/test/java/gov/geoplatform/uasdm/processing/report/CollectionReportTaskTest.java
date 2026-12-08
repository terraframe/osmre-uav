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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.exceptions.verification.NoInteractionsWanted;

import gov.geoplatform.uasdm.AbstractSpringTest;
import gov.geoplatform.uasdm.bus.CollectionReport;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.graph.Platform;
import gov.geoplatform.uasdm.graph.Product;
import gov.geoplatform.uasdm.graph.Sensor;
import gov.geoplatform.uasdm.graph.UAV;
import gov.geoplatform.uasdm.graph.UasComponent;
import gov.geoplatform.uasdm.model.CollectionIF;
import gov.geoplatform.uasdm.model.DocumentIF;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.processing.report.CollectionReportTask.Type;
import net.geoprism.account.GeoprismActorIF;

/**
 * {@link CollectionReportTask} only dispatches to a static method of
 * {@link CollectionReport} based on its {@link Type}, so these tests replace
 * {@link CollectionReport} with a static mock and check which method is
 * called. The static mock is bound to the current thread, so the task is run
 * directly instead of through {@link CollectionReportFacade}.
 */
public class CollectionReportTaskTest extends AbstractSpringTest
{
  private MockedStatic<CollectionReport> report;

  @Before
  public void setUp()
  {
    this.report = mockStatic(CollectionReport.class);
  }

  @After
  public void tearDown()
  {
    this.report.close();
  }

  @Test
  public void testGetType()
  {
    CollectionReportTask task = new CollectionReportTask(Type.SIZE, mock(CollectionIF.class));

    Assert.assertEquals(Type.SIZE, task.getType());
  }

  @Test
  public void testGetCollection()
  {
    Collection collection = mock(Collection.class);
    DocumentIF document = mock(DocumentIF.class);

    CollectionReportTask task = new CollectionReportTask(Type.DOCUMENT, collection, document);

    Assert.assertArrayEquals(new Object[] { collection, document }, (Object[]) task.getCollection());
  }

  @Test
  public void testUpdate()
  {
    UasComponentIF component = mock(UasComponentIF.class);

    new CollectionReportTask(Type.UPDATE, component).run();

    this.report.verify(() -> CollectionReport.update(component));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testUpdateWithCollectionUsesComponentOverload()
  {
    // The UPDATE type casts to UasComponentIF, so a Collection must not be
    // routed to the CollectionReport.update(Collection) overload
    Collection collection = mock(Collection.class);

    new CollectionReportTask(Type.UPDATE, collection).run();

    this.report.verify(() -> CollectionReport.update((UasComponentIF) collection));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testUAV()
  {
    UAV uav = mock(UAV.class);

    new CollectionReportTask(Type.UAV, uav).run();

    this.report.verify(() -> CollectionReport.update(uav));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testSensor()
  {
    Sensor sensor = mock(Sensor.class);

    new CollectionReportTask(Type.SENSOR, sensor).run();

    this.report.verify(() -> CollectionReport.update(sensor));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testPlatform()
  {
    Platform platform = mock(Platform.class);

    new CollectionReportTask(Type.PLATFORM, platform).run();

    this.report.verify(() -> CollectionReport.update(platform));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDocument()
  {
    Collection collection = mock(Collection.class);
    DocumentIF document = mock(DocumentIF.class);

    new CollectionReportTask(Type.DOCUMENT, collection, document).run();

    this.report.verify(() -> CollectionReport.update(collection, document));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testProduct()
  {
    Product product = mock(Product.class);

    new CollectionReportTask(Type.PRODUCT, product).run();

    this.report.verify(() -> CollectionReport.update(product));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testUser()
  {
    GeoprismActorIF actor = mock(GeoprismActorIF.class);

    new CollectionReportTask(Type.USER, actor).run();

    this.report.verify(() -> CollectionReport.update(actor));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testIncludeSize()
  {
    CollectionIF collection = mock(CollectionIF.class);

    new CollectionReportTask(Type.INCLUDE_SIZE, collection).run();

    this.report.verify(() -> CollectionReport.updateIncludeSize(collection));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testSize()
  {
    CollectionIF collection = mock(CollectionIF.class);

    new CollectionReportTask(Type.SIZE, collection).run();

    this.report.verify(() -> CollectionReport.updateSize(collection));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDeleteCollection()
  {
    Collection collection = mock(Collection.class);

    new CollectionReportTask(Type.DELETE_COLLECTION, collection).run();

    this.report.verify(() -> CollectionReport.handleDelete(collection));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDeleteUAV()
  {
    UAV uav = mock(UAV.class);

    new CollectionReportTask(Type.DELETE_UAV, uav).run();

    this.report.verify(() -> CollectionReport.handleDelete(uav));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDeleteProduct()
  {
    UasComponent component = mock(UasComponent.class);

    new CollectionReportTask(Type.DELETE_PRODUCT, component).run();

    this.report.verify(() -> CollectionReport.handleDeleteProduct(component));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDeleteUser()
  {
    GeoprismActorIF actor = mock(GeoprismActorIF.class);

    new CollectionReportTask(Type.DELETE_USER, actor).run();

    this.report.verify(() -> CollectionReport.handleDelete(actor));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDeleteSensor()
  {
    Sensor sensor = mock(Sensor.class);

    new CollectionReportTask(Type.DELETE_SENSOR, sensor).run();

    this.report.verify(() -> CollectionReport.handleDelete(sensor));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDeletePlatform()
  {
    Platform platform = mock(Platform.class);

    new CollectionReportTask(Type.DELETE_PLATFORM, platform).run();

    this.report.verify(() -> CollectionReport.handleDelete(platform));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testDownloadCount()
  {
    CollectionIF collection = mock(CollectionIF.class);

    new CollectionReportTask(Type.DOWNLOAD_COUNT, collection).run();

    this.report.verify(() -> CollectionReport.updateDownloadCount(collection));
    this.report.verifyNoMoreInteractions();
  }

  @Test
  public void testExceptionIsSwallowed()
  {
    CollectionIF collection = mock(CollectionIF.class);

    this.report.when(() -> CollectionReport.updateSize(collection)).thenThrow(new RuntimeException("Test exception"));

    // Must not throw
    new CollectionReportTask(Type.SIZE, collection).run();

    this.report.verify(() -> CollectionReport.updateSize(collection));
  }

  @Test
  public void testMissingComponentIsSwallowed()
  {
    // Indexing the empty component array throws, which the task swallows
    new CollectionReportTask(Type.SIZE).run();

    this.report.verifyNoInteractions();
  }

  @Test
  public void testMissingDocumentIsSwallowed()
  {
    new CollectionReportTask(Type.DOCUMENT, mock(Collection.class)).run();

    this.report.verifyNoInteractions();
  }

  @Test
  public void testWrongComponentTypeIsSwallowed()
  {
    // A UAV task given a Sensor fails the cast, which the task swallows
    new CollectionReportTask(Type.UAV, mock(Sensor.class)).run();

    this.report.verifyNoInteractions();
  }

  @Test
  public void testEveryTypeIsDispatched()
  {
    // Guards against a new Type being added without a branch in run()
    for (Type type : Type.values())
    {
      this.report.clearInvocations();

      new CollectionReportTask(type, argumentsFor(type)).run();

      try
      {
        this.report.verifyNoInteractions();

        Assert.fail("Type [" + type + "] was not dispatched to CollectionReport");
      }
      catch (NoInteractionsWanted e)
      {
        // Expected: the task called CollectionReport
      }
    }
  }

  private static Object[] argumentsFor(Type type)
  {
    switch (type)
    {
      case UPDATE:
        return new Object[] { mock(UasComponentIF.class) };
      case UAV:
      case DELETE_UAV:
        return new Object[] { mock(UAV.class) };
      case SENSOR:
      case DELETE_SENSOR:
        return new Object[] { mock(Sensor.class) };
      case PLATFORM:
      case DELETE_PLATFORM:
        return new Object[] { mock(Platform.class) };
      case DOCUMENT:
        return new Object[] { mock(Collection.class), mock(DocumentIF.class) };
      case PRODUCT:
        return new Object[] { mock(Product.class) };
      case USER:
      case DELETE_USER:
        return new Object[] { mock(GeoprismActorIF.class) };
      case INCLUDE_SIZE:
      case SIZE:
      case DOWNLOAD_COUNT:
        return new Object[] { mock(CollectionIF.class) };
      case DELETE_COLLECTION:
        return new Object[] { mock(Collection.class) };
      case DELETE_PRODUCT:
        return new Object[] { mock(UasComponent.class) };
      default:
        throw new IllegalArgumentException("No test arguments for type [" + type + "]");
    }
  }
}
