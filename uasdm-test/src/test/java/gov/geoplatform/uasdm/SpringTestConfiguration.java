package gov.geoplatform.uasdm;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.web.WebAppConfiguration;

import gov.geoplatform.uasdm.config.TestConfig;

/**
 * Spring configuration shared by all tests: loads {@link TestConfig} in a web
 * application context, which {@code @EnableWebMvc} in SpringAppConfig requires.
 * The web context also provides a mock ServletContext, request and response
 * for beans which autowire them.
 *
 * JUnit 4 does not support {@code @RunWith} as a meta-annotation, so test
 * classes should extend {@link AbstractSpringTest}, which declares both.
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@ContextConfiguration(classes = { TestConfig.class })
@WebAppConfiguration
public @interface SpringTestConfiguration
{
}
