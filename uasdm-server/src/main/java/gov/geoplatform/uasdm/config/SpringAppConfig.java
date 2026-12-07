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

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import org.springframework.web.servlet.ViewResolver;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.view.InternalResourceViewResolver;
import org.springframework.web.servlet.view.JstlView;

import gov.geoplatform.uasdm.AppProperties;
import me.desair.tus.server.TusFileUploadService;
import me.desair.tus.server.upload.UuidUploadIdFactory;
import net.geoprism.EncodingFilter;
import net.geoprism.spring.web.JsonExceptionHandler;

@Configuration
@EnableWebMvc
@EnableScheduling
@ComponentScan(basePackages = { //
    "net.geoprism.registry.controller", //
    "net.geoprism.registry.service", //
    "net.geoprism.registry.service.business", //
    "net.geoprism.rbac", //
    "net.geoprism.registry.spring", //
    "net.geoprism.spring", //
    "gov.geoplatform.uasdm.cog",
    "gov.geoplatform.uasdm.controller", //
    "gov.geoplatform.uasdm.index", //
    "gov.geoplatform.uasdm.odm",
    "gov.geoplatform.uasdm.remote",
    "gov.geoplatform.uasdm.service",
    "gov.geoplatform.uasdm.processing",
    "gov.geoplatform.uasdm.service.business",
    "gov.geoplatform.uasdm.session",
    "gov.geoplatform.uasdm.maintenance",
    "gov.geoplatform.uasdm.config"}, excludeFilters = { //
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "net.geoprism.registry.service.SessionFilter"), //
        @ComponentScan.Filter(type = FilterType.REGEX, pattern = "net.geoprism.registry.controller.*"), //
})
public class SpringAppConfig implements WebMvcConfigurer
{
  @Bean(name = "multipartResolver")
  public MultipartResolver multipartResolver()
  {
    StandardServletMultipartResolver resolver = new StandardServletMultipartResolver();
    // resolver.setMaxUploadSize(-1);
    resolver.setResolveLazily(true);
    
    return resolver;
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry)
  {
    registry.addResourceHandler("/**").addResourceLocations("classpath:/static/", "/resources/", "/");
  }

  @Bean
  public ViewResolver internalResourceViewResolver()
  {
    InternalResourceViewResolver bean = new InternalResourceViewResolver();
    bean.setViewClass(JstlView.class);
    bean.setPrefix("");
    bean.setSuffix("");
    return bean;
  }

  // @Bean
  // @Override
  // public FormattingConversionService mvcConversionService()
  // {
  // DefaultFormattingConversionService conversionService = new
  // DefaultFormattingConversionService(false);
  //
  // DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("GMT");
  //// dateTimeFormatter.withZone(ZoneId.of(GeoRegistryUtil.SYSTEM_TIMEZONE.getID()));
  //
  // DateTimeFormatterRegistrar dateTimeRegistrar = new
  // DateTimeFormatterRegistrar();
  // dateTimeRegistrar.setDateFormatter(dateTimeFormatter);
  // dateTimeRegistrar.setDateTimeFormatter(dateTimeFormatter);
  // dateTimeRegistrar.registerFormatters(conversionService);
  //
  // DateFormatter dateFormatter = new DateFormatter("GMT");
  //// dateFormatter.setTimeZone(GeoRegistryUtil.SYSTEM_TIMEZONE);
  //
  // DateFormatterRegistrar dateRegistrar = new DateFormatterRegistrar();
  // dateRegistrar.setFormatter(dateFormatter);
  // dateRegistrar.registerFormatters(conversionService);
  //
  // return conversionService;
  // }

  @Override
  public void configureMessageConverters(List<HttpMessageConverter<?>> converters)
  {
    // GsonHttpMessageConverter msgConverter = new GsonHttpMessageConverter();
    // Gson gson = new GsonBuilder().setPrettyPrinting().create();
    // msgConverter.setGson(gson);
    // converters.add(msgConverter);
  }

//  @Bean
//  Filter sessionFilter()
//  {
//    return new SessionFilter();
//  }

  @Bean
  JsonExceptionHandler errorHandler()
  {
    return new JsonExceptionHandler();
  }

  @Bean
  EncodingFilter encodingFilter()
  {
    return new EncodingFilter();
  }

  @Bean
  TusFileUploadService tusFileUploadService()
  {
    String storagePath = AppProperties.getUploadDirectory().getAbsolutePath();
    long expirationPeriod = AppProperties.getChunkExpireTime() * 1000 * 60 * 60 * 24;

    return new TusFileUploadService() //
        .withUploadExpirationPeriod(expirationPeriod) //
        .withStoragePath(storagePath) //
        .withUploadUri("/.*api/tus-upload") //
        .withUploadIdFactory(new UuidUploadIdFactory());
  }
  
  @Override
  public void configureAsyncSupport(AsyncSupportConfigurer configurer)
  {
    configurer.setDefaultTimeout(-1);
  }

}
