package gov.geoplatform.uasdm;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import gov.geoplatform.uasdm.config.SpringAppConfig;
import gov.geoplatform.uasdm.mock.MockIndex;
import gov.geoplatform.uasdm.mock.MockODMService;
import gov.geoplatform.uasdm.odm.ODMServiceIF;
import gov.geoplatform.uasdm.remote.RemoteFileService;
import gov.geoplatform.uasdm.service.IndexService;
import gov.geoplatform.uasdm.service.MockRemoteFileService;
import gov.geoplatform.uasdm.service.MockTiTillerFactoryService;
import gov.geoplatform.uasdm.service.NoOpEmailBusinessService;
import gov.geoplatform.uasdm.service.TiTillerFactoryService;
import net.geoprism.registry.service.business.EmailBusinessServiceIF;

public class TestConfig extends SpringAppConfig
{
  /**
   * Replaces the real ODMService, which talks to a NodeODM server, with a mock.
   */
  @Bean
  @Primary
  public ODMServiceIF mockOdmService()
  {
    return new MockODMService();
  }

  /**
   * Replaces the S3 service with a mock which records the actions it receives.
   * Tests reset it with {@link MockRemoteFileService#clear()}.
   */
  @Bean
  @Primary
  public RemoteFileService mockRemoteFileService()
  {
    return new MockRemoteFileService();
  }

  /**
   * Keeps tests from sending email.
   */
  @Bean
  @Primary
  public EmailBusinessServiceIF noOpEmailBusinessService()
  {
    return new NoOpEmailBusinessService();
  }

  /**
   * Replaces the TiTiler proxies with mocks which return fixed responses
   * instead of calling a TiTiler server.
   */
  @Bean
  @Primary
  public TiTillerFactoryService mockTiTillerFactoryService()
  {
    return new MockTiTillerFactoryService();
  }

  /**
   * Replaces the Elasticsearch index with a mock which records the actions it
   * receives. Tests reset it with {@link MockIndex#reset()}.
   */
  @Bean
  @Primary
  public IndexService mockIndexService()
  {
    return new MockIndex();
  }
}
