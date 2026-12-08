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
package gov.geoplatform.uasdm.service.business;

import java.util.Arrays;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.geoprism.EmailSetting;
import net.geoprism.registry.service.business.EmailBusinessServiceIF;

/**
 * Email service for tests which never sends email or touches the stored email
 * settings. Sent emails are only logged.
 */
public class NoOpEmailBusinessService implements EmailBusinessServiceIF
{
  private static final Logger logger = LoggerFactory.getLogger(NoOpEmailBusinessService.class);

  @Override
  public void sendEmail(String subject, String body, String[] toAddresses)
  {
    logger.info("Email not sent (no-op): subject [{}] to {}", subject, toAddresses == null ? "[]" : Arrays.toString(toAddresses));
  }

  @Override
  public void sendTestEmail()
  {
    logger.info("Test email not sent (no-op)");
  }

  /**
   * Returns the setting unchanged without persisting it.
   */
  @Override
  public EmailSetting apply(EmailSetting setting, boolean editing)
  {
    return setting;
  }

  /**
   * There are no stored settings.
   */
  @Override
  public EmailSetting getDefault()
  {
    return null;
  }

  /**
   * There are no stored settings.
   */
  @Override
  public EmailSetting editDefault()
  {
    return null;
  }
}
