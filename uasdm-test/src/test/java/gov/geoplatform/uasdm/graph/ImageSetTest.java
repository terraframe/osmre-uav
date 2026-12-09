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
package gov.geoplatform.uasdm.graph;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import com.runwaysdk.session.Request;

import gov.geoplatform.uasdm.Area51DataTest;
import gov.geoplatform.uasdm.GenericException;
import gov.geoplatform.uasdm.test.Area51DataSet;
import gov.geoplatform.uasdm.test.TestDataSet;
import gov.geoplatform.uasdm.test.TestUserInfo;
import gov.geoplatform.uasdm.view.AssignImageSetView;

/**
 * Tests locking an {@link ImageSet}: only an admin or the owner of its
 * component may lock or unlock it.
 */
public class ImageSetTest extends Area51DataTest
{
  private String oid;

  @Override
  @Before
  @Request
  public void setUp()
  {
    super.setUp();

    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();

    // Give the document a location, so it is not read from the image
    Document document = Area51DataSet.RAW_DOCUMENT.getServerObject();
    document.setPoint(Area51DataSet.SITE_AREA_51.getGeoPoint());
    document.apply();

    AssignImageSetView view = new AssignImageSetView();
    view.setIsNew(true);
    view.setName("test_image_set");
    view.setCollectionId(collection.getOid());
    view.setDocumentId(document.getOid());

    this.oid = collection.createImageSetIfNotExist(view).getOid();
  }

  @Override
  @After
  @Request
  public void tearDown()
  {
    ImageSet set = ImageSet.get(this.oid);

    if (set != null)
    {
      set.delete();
    }

    super.tearDown();
  }

  @Test
  public void testToggleLockByAdmin()
  {
    // The Area51 admin inherits the admin role rather than having it directly
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_ADMIN, () -> {
      ImageSet.get(this.oid).toggleLock();

      ImageSet locked = ImageSet.get(this.oid);

      Assert.assertTrue(locked.isLocked());
      Assert.assertEquals(Area51DataSet.USER_ADMIN.getServerObject().getOid(), locked.getLockedByOid());

      // Toggling again unlocks it
      locked.toggleLock();

      Assert.assertFalse(ImageSet.get(this.oid).isLocked());
    });
  }

  @Test
  public void testToggleLockByOwner()
  {
    setCollectionOwner(Area51DataSet.USER_STANDARD);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      ImageSet.get(this.oid).toggleLock();

      Assert.assertTrue(ImageSet.get(this.oid).isLocked());
    });
  }

  @Test
  public void testToggleLockByOtherUser()
  {
    setCollectionOwner(Area51DataSet.USER_ADMIN);

    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      try
      {
        ImageSet.get(this.oid).toggleLock();

        Assert.fail("A user locked an image set of a component they do not own");
      }
      catch (GenericException e)
      {
        // Expected
      }
    });

    Assert.assertFalse(isLocked(this.oid));
  }

  @Test
  public void testToggleLockOfComponentWithoutOwner()
  {
    // The test collection has no owner
    TestDataSet.executeRequestAsUser(Area51DataSet.USER_STANDARD, () -> {
      try
      {
        ImageSet.get(this.oid).toggleLock();

        Assert.fail("A user locked an image set of a component without an owner");
      }
      catch (GenericException e)
      {
        // Expected
      }
    });

    Assert.assertFalse(isLocked(this.oid));
  }

  @Test(expected = GenericException.class)
  @Request
  public void testToggleLockWithoutSession()
  {
    ImageSet.get(this.oid).toggleLock();
  }

  @Request
  private static void setCollectionOwner(TestUserInfo user)
  {
    Collection collection = Area51DataSet.COLLECTION_FISHBED.getServerObject();
    collection.setOwner(user.getServerObject());
    collection.apply(false);
  }

  @Request
  private static boolean isLocked(String oid)
  {
    return ImageSet.get(oid).isLocked();
  }
}
