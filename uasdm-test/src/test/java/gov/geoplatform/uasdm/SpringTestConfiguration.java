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
