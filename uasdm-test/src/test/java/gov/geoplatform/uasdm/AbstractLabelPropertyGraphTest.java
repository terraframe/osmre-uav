package gov.geoplatform.uasdm;

import java.util.Date;
import java.util.List;

import org.junit.Assert;
import org.springframework.beans.factory.annotation.Autowired;

import com.runwaysdk.business.graph.GraphQuery;
import com.runwaysdk.business.graph.VertexObject;

import gov.geoplatform.uasdm.graph.SynchronizationEdge;
import gov.geoplatform.uasdm.mock.MockRegistryConnectionBuilder;
import net.geoprism.graph.LabeledPropertyGraphSynchronization;
import net.geoprism.registry.lpg.adapter.RegistryConnectorFactory;
import net.geoprism.registry.service.business.LabeledPropertyGraphSynchronizationBusinessServiceIF;

public abstract class AbstractLabelPropertyGraphTest extends AbstractBuildDataOnceTest
{
  @Autowired
  private LabeledPropertyGraphSynchronizationBusinessServiceIF service;

  protected static LabeledPropertyGraphSynchronization         synchronization;

  /**
   * The uid of the location the site is linked to
   */
  protected static String                                      uid;

  @Override
  public void beforeClassSetup() throws Exception
  {
    super.beforeClassSetup();

    RegistryConnectorFactory.setBuilder(new MockRegistryConnectionBuilder());

    // The synchronization needs a user session
    this.execute(() -> {
      synchronization = new LabeledPropertyGraphSynchronization();
      synchronization.setUrl("https://localhost:8443/georegistry/");
      synchronization.setRemoteType("TEST");
      synchronization.getDisplayLabel().setValue("Test");
      synchronization.setRemoteEntry("TEST");
      synchronization.setForDate(new Date());
      synchronization.setRemoteVersion("TEST");
      synchronization.setVersionNumber(0);
      synchronization.apply();

      this.service.execute(synchronization);

      SynchronizationEdge edge = SynchronizationEdge.get(synchronization.getVersion());

      List<VertexObject> locations = new GraphQuery<VertexObject>("SELECT EXPAND(out) FROM " + edge.getGraphEdge().getDbClassName()).getResults();

      Assert.assertEquals(1, locations.size());

      uid = locations.get(0).getObjectValue("uid");
    });

  }

  @Override
  public void afterClassSetup() throws Exception
  {
    if (synchronization != null)
    {
      String oid = synchronization.getOid();

      // // The synchronization takes long enough for the session to expire
      // testData.logOut();
      // testData.logIn();

      this.execute(() -> {
        this.service.delete(LabeledPropertyGraphSynchronization.get(oid));
      });
    }

    super.afterClassSetup();
  }

}
