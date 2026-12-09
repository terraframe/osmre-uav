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
package gov.geoplatform.uasdm.view;

import java.util.Collections;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.graph.Collection;
import gov.geoplatform.uasdm.model.ProductIF;
import gov.geoplatform.uasdm.model.UasComponentIF;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.test.TestUserInfo;

/**
 * Tests {@link Converter}. The product view is only removable by an admin or
 * the owner of the product's component.
 */
public class ConverterTest extends Area51DataTest
{
  @Test
  public void testProductViewRemovableByAdmin()
  {
    Assert.assertTrue(isRemovable(Area51DataSet.USER_ADMIN));
  }

  @Test
  public void testProductViewWithoutOwner()
  {
    // The test collection has no owner
    Assert.assertNull(getCollectionOwnerOid());

    Assert.assertFalse(isRemovable(Area51DataSet.USER_STANDARD));
  }

  @Test
  public void testProductViewOfOtherUser()
  {
    setCollectionOwner(Area51DataSet.USER_ADMIN);

    Assert.assertFalse(isRemovable(Area51DataSet.USER_STANDARD));
  }

  @Test
  public void testProductViewRemovableByOwner()
  {
    setCollectionOwner(Area51DataSet.USER_STANDARD);

    Assert.assertTrue(isRemovable(Area51DataSet.USER_STANDARD));
  }

  /**
   * Builds the view of the test product as the given user, with the
   * components from the site down to the collection, as ProductService does.
   */
  private static boolean isRemovable(TestUserInfo user)
  {
    boolean[] removable = new boolean[1];

    TestDataSet.executeRequestAsUser(user, () -> {
      Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
      ProductIF product = Area51DataSet.PRODUCT.getServerObject();

      List<UasComponentIF> components = collection.getAncestors(false);
      Collections.reverse(components);
      components.add(collection);

      removable[0] = Converter.toView(product, components).isRemovable();
    });

    return removable[0];
  }

  @Request
  private static void setCollectionOwner(TestUserInfo user)
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setOwner(user.getServerObject());
    collection.apply(false);
  }

  @Request
  private static String getCollectionOwnerOid()
  {
    return Area51DataSet.COLLECTION_FISHBED.getServerObject().getOwnerOid();
  }
}
