package gov.geoplatform.uasdm.config;

import org.mockito.Answers;
import org.mockito.Mockito;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockReset;

import gov.geoplatform.uasdm.mock.MockIndex;
import gov.geoplatform.uasdm.mock.ODMServiceDefaultAnswer;
import gov.geoplatform.uasdm.mock.RemoteFileServiceDefaultAnswer;
import gov.geoplatform.uasdm.odm.ODMServiceIF;
import gov.geoplatform.uasdm.processing.ArtifactProcessorFactory;
import gov.geoplatform.uasdm.remote.RemoteFileService;
import gov.geoplatform.uasdm.service.business.IndexService;
import gov.geoplatform.uasdm.service.business.MockTiTillerFactoryService;
import gov.geoplatform.uasdm.service.business.NoOpEmailBusinessService;
import gov.geoplatform.uasdm.service.business.TiTillerFactoryService;
import net.geoprism.registry.service.business.EmailBusinessServiceIF;

public class TestConfig extends SpringAppConfig
{
  /**
   * Replaces the ODMService, which talks to a NodeODM server, with a Mockito
   * mock. Its behaviour comes from its default answer rather than from stubs,
   * so it is never re-stubbed while ODM tasks on background threads are using
   * it. Spring resets it after each test, which clears recorded calls and any
   * when(...) overrides but keeps the default answer.
   */
  @Bean
  @Primary
  public ODMServiceIF mockODMService()
  {
    return Mockito.mock(ODMServiceIF.class, MockReset.withSettings(MockReset.AFTER).defaultAnswer(new ODMServiceDefaultAnswer()));
  }

  /**
   * Replaces the S3 service with a Mockito mock. See
   * {@link #mockODMService()}.
   */
  @Bean
  @Primary
  public RemoteFileService mockRemoteFileService()
  {
    return Mockito.mock(RemoteFileService.class, MockReset.withSettings(MockReset.AFTER).defaultAnswer(new RemoteFileServiceDefaultAnswer()));
  }

  /**
   * Wraps the artifact processor factory in a Mockito mock which calls the
   * real methods, so uploads are still processed with GDAL unless a test
   * stubs the factory, as OrthoProcessingTaskTest does. Stub it with
   * doReturn(...).when(...): when(...) would call the real method.
   */
  @Bean
  @Primary
  public ArtifactProcessorFactory mockArtifactProcessorFactory()
  {
    return Mockito.mock(ArtifactProcessorFactory.class, MockReset.withSettings(MockReset.AFTER).defaultAnswer(Answers.CALLS_REAL_METHODS));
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
