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
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes files from the temp directory which have not been modified within
 * the retention period, along with any directories which that leaves empty.
 * The temp directory itself is never deleted.
 */
@Component
public class TempFileCleanupJob
{
  private static final Logger log = LoggerFactory.getLogger(TempFileCleanupJob.class);

  /**
   * The number of files and directories deleted by one cleanup.
   */
  public static record Result(int filesDeleted, int directoriesDeleted)
  {
  }

  /**
   * Directory to clean.
   */
  private final Path          root;

  /**
   * Files and directories last modified longer ago than this are deleted.
   */
  private final Duration      retention;

  private final Clock         clock;

  /**
   * @param tempDir
   *          Directory to clean. Defaults to java.io.tmpdir if not set.
   * @param retentionDays
   *          Retention in days. Files older than this are deleted.
   */
  @Autowired
  public TempFileCleanupJob(@Value("${app.temp-dir:#{systemProperties['java.io.tmpdir']}}") String tempDir, @Value("${app.temp-retention-days:10}") long retentionDays)
  {
    this(Paths.get(tempDir), Duration.ofDays(retentionDays), Clock.systemUTC());
  }

  TempFileCleanupJob(Path root, Duration retention, Clock clock)
  {
    this.root = root;
    this.retention = retention;
    this.clock = clock;
  }

  /**
   * Runs once a day at 03:00. Cron format: second minute hour day-of-month
   * month day-of-week
   */
  @Scheduled(cron = "0 0 3 * * *")
  public void scheduledCleanup()
  {
    Result result = this.cleanUp();

    log.info("TempFileCleanupJob: deleted {} files and {} empty directories from '{}'", result.filesDeleted(), result.directoriesDeleted(), this.root);
  }

  /**
   * Deletes regular files under the root which were last modified before the
   * retention cutoff, then deletes any directory under the root which is empty
   * and was last modified before the cutoff. A directory's age is taken from
   * before this cleanup deleted anything from it, so a directory emptied by
   * this cleanup is removed in the same run, while a recently created empty
   * directory is kept.
   *
   * Failures to read or delete individual entries are logged and skipped.
   */
  public Result cleanUp()
  {
    if (!Files.isDirectory(this.root))
    {
      log.debug("TempFileCleanupJob: '{}' is not a directory, skipping cleanup", this.root);

      return new Result(0, 0);
    }

    final Instant cutoff = this.clock.instant().minus(this.retention);

    log.debug("TempFileCleanupJob: cleaning '{}' for entries older than {} ({})", this.root, cutoff, this.retention);

    final Map<Path, FileTime> directoryTimes = new HashMap<>();
    final int[] files = { 0 };
    final int[] directories = { 0 };

    try
    {
      Files.walkFileTree(this.root, new SimpleFileVisitor<Path>()
      {
        @Override
        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs)
        {
          // Record the time before any of the directory's contents are deleted,
          // which updates its last modified time
          directoryTimes.put(dir, attrs.lastModifiedTime());

          return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
        {
          // Symbolic links and other special files are left alone
          if (attrs.isRegularFile() && attrs.lastModifiedTime().toInstant().isBefore(cutoff))
          {
            try
            {
              Files.delete(file);
              files[0]++;

              log.debug("TempFileCleanupJob: deleted {}", file);
            }
            catch (IOException e)
            {
              log.warn("TempFileCleanupJob: failed to delete {}", file, e);
            }
          }

          return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException e)
        {
          log.warn("TempFileCleanupJob: unable to read {}", file, e);

          return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult postVisitDirectory(Path dir, IOException e)
        {
          if (e != null)
          {
            log.warn("TempFileCleanupJob: error reading directory {}", dir, e);
          }

          FileTime lastModified = directoryTimes.remove(dir);

          if (!dir.equals(root) && lastModified != null && lastModified.toInstant().isBefore(cutoff) && isEmpty(dir))
          {
            try
            {
              Files.delete(dir);
              directories[0]++;

              log.debug("TempFileCleanupJob: deleted empty directory {}", dir);
            }
            catch (IOException ex)
            {
              log.warn("TempFileCleanupJob: failed to delete directory {}", dir, ex);
            }
          }

          return FileVisitResult.CONTINUE;
        }
      });
    }
    catch (IOException e)
    {
      log.warn("TempFileCleanupJob: error walking directory {}", this.root, e);
    }

    return new Result(files[0], directories[0]);
  }

  private static boolean isEmpty(Path dir)
  {
    try (DirectoryStream<Path> children = Files.newDirectoryStream(dir))
    {
      return !children.iterator().hasNext();
    }
    catch (IOException e)
    {
      return false;
    }
  }
}
