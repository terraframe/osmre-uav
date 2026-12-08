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
package gov.geoplatform.uasdm.maintenance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Plain unit test: no Spring context or database is needed.
 */
public class TempFileCleanupJobTest
{
  private static final Instant  NOW       = Instant.parse("2026-01-15T03:00:00Z");

  private static final Duration RETENTION = Duration.ofDays(10);

  private static final Duration OLD       = RETENTION.plusDays(1);

  private static final Duration NEW       = Duration.ofHours(1);

  @Rule
  public TemporaryFolder        folder    = new TemporaryFolder();

  private Path                  root;

  private TempFileCleanupJob    job;

  @Before
  public void setUp() throws IOException
  {
    this.root = this.folder.newFolder("temp").toPath();
    this.job = new TempFileCleanupJob(this.root, RETENTION, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  private static void setAge(Path path, Duration age) throws IOException
  {
    Files.setLastModifiedTime(path, FileTime.from(NOW.minus(age)));
  }

  private Path file(String name, Duration age) throws IOException
  {
    Path path = this.root.resolve(name);
    Files.createDirectories(path.getParent());
    Files.writeString(path, name);

    setAge(path, age);

    return path;
  }

  /**
   * Creating a directory's contents updates its last modified time, so call
   * this after the contents have been created.
   */
  private Path dir(String name, Duration age) throws IOException
  {
    Path path = Files.createDirectories(this.root.resolve(name));

    setAge(path, age);

    return path;
  }

  @Test
  public void testDeletesOldFilesAndKeepsNewFiles() throws IOException
  {
    Path old = this.file("old.tmp", OLD);
    Path recent = this.file("new.tmp", NEW);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    Assert.assertFalse(Files.exists(old));
    Assert.assertTrue(Files.exists(recent));
    Assert.assertEquals(1, result.filesDeleted());
    Assert.assertEquals(0, result.directoriesDeleted());
  }

  @Test
  public void testFileAtCutoffIsKept() throws IOException
  {
    Path atCutoff = this.file("cutoff.tmp", RETENTION);
    Path justBefore = this.file("before.tmp", RETENTION.plusSeconds(1));

    TempFileCleanupJob.Result result = this.job.cleanUp();

    // Only files modified strictly before the cutoff are deleted
    Assert.assertTrue(Files.exists(atCutoff));
    Assert.assertFalse(Files.exists(justBefore));
    Assert.assertEquals(1, result.filesDeleted());
  }

  @Test
  public void testDeletesNestedOldFilesAndEmptiedDirectories() throws IOException
  {
    Path deep = this.file("a/b/c/old.tmp", OLD);
    this.dir("a/b/c", OLD);
    this.dir("a/b", OLD);
    this.dir("a", OLD);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    // Deleting the file updates each directory's time, but the directories are
    // still removed in the same run, deepest first
    Assert.assertFalse(Files.exists(deep));
    Assert.assertFalse(Files.exists(this.root.resolve("a")));
    Assert.assertEquals(1, result.filesDeleted());
    Assert.assertEquals(3, result.directoriesDeleted());
  }

  @Test
  public void testKeepsDirectoryWithRemainingFiles() throws IOException
  {
    Path old = this.file("work/old.tmp", OLD);
    Path recent = this.file("work/new.tmp", NEW);
    Path work = this.dir("work", OLD);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    Assert.assertFalse(Files.exists(old));
    Assert.assertTrue(Files.exists(recent));
    Assert.assertTrue(Files.isDirectory(work));
    Assert.assertEquals(1, result.filesDeleted());
    Assert.assertEquals(0, result.directoriesDeleted());
  }

  @Test
  public void testKeepsNewEmptyDirectory() throws IOException
  {
    // For example a working directory another task has only just created
    Path recent = this.dir("in-progress", NEW);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    Assert.assertTrue(Files.isDirectory(recent));
    Assert.assertEquals(0, result.directoriesDeleted());
  }

  @Test
  public void testDeletesOldEmptyDirectory() throws IOException
  {
    Path old = this.dir("abandoned", OLD);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    Assert.assertFalse(Files.exists(old));
    Assert.assertEquals(1, result.directoriesDeleted());
  }

  @Test
  public void testNeverDeletesRoot() throws IOException
  {
    this.file("old.tmp", OLD);
    setAge(this.root, OLD);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    // The root is left in place even though it is old and now empty
    Assert.assertTrue(Files.isDirectory(this.root));
    Assert.assertEquals(1, result.filesDeleted());
    Assert.assertEquals(0, result.directoriesDeleted());

    // A second run still works
    Assert.assertEquals(new TempFileCleanupJob.Result(0, 0), this.job.cleanUp());
  }

  @Test
  public void testEmptyRoot()
  {
    Assert.assertEquals(new TempFileCleanupJob.Result(0, 0), this.job.cleanUp());
    Assert.assertTrue(Files.isDirectory(this.root));
  }

  @Test
  public void testMissingRoot()
  {
    TempFileCleanupJob missing = new TempFileCleanupJob(this.root.resolve("does-not-exist"), RETENTION, Clock.fixed(NOW, ZoneOffset.UTC));

    Assert.assertEquals(new TempFileCleanupJob.Result(0, 0), missing.cleanUp());
  }

  @Test
  public void testRootIsAFile() throws IOException
  {
    Path file = this.file("not-a-directory.tmp", OLD);

    TempFileCleanupJob notADirectory = new TempFileCleanupJob(file, RETENTION, Clock.fixed(NOW, ZoneOffset.UTC));

    Assert.assertEquals(new TempFileCleanupJob.Result(0, 0), notADirectory.cleanUp());
    Assert.assertTrue(Files.exists(file));
  }

  @Test
  public void testLeavesSymbolicLinks() throws IOException
  {
    Path target = this.folder.newFile("outside.tmp").toPath();
    setAge(target, OLD);

    Path link = Files.createSymbolicLink(this.root.resolve("link.tmp"), target);

    TempFileCleanupJob.Result result = this.job.cleanUp();

    // Neither the link nor the file it points to outside the root is deleted
    Assert.assertTrue(Files.isSymbolicLink(link));
    Assert.assertTrue(Files.exists(target));
    Assert.assertEquals(0, result.filesDeleted());
  }

  @Test
  public void testContinuesPastUnreadableDirectory() throws IOException
  {
    Path lockedFile = this.file("locked/old.tmp", OLD);
    Path locked = this.dir("locked", OLD);
    Path other = this.file("other/old.tmp", OLD);
    this.dir("other", OLD);

    Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("---------"));

    try
    {
      // Permissions are not enforced when running as root
      Assume.assumeFalse(Files.isReadable(locked));

      TempFileCleanupJob.Result result = this.job.cleanUp();

      // The unreadable directory is skipped and everything else is cleaned
      Assert.assertFalse(Files.exists(other));
      Assert.assertFalse(Files.exists(this.root.resolve("other")));
      Assert.assertTrue(Files.isDirectory(locked));
      Assert.assertEquals(1, result.filesDeleted());
      Assert.assertEquals(1, result.directoriesDeleted());
    }
    finally
    {
      // Restore access so the temporary folder can be removed
      Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
    }

    Assert.assertTrue(Files.exists(lockedFile));
  }
}
