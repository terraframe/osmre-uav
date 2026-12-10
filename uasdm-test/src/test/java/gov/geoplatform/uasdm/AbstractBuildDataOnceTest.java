package gov.geoplatform.uasdm;

/**
 * Builds the Area51Dataset once for the entire test class
 */
public abstract class AbstractBuildDataOnceTest extends Area51DataTest
{
  @Override
  public void beforeClassSetup() throws Exception
  {
    super.beforeClassSetup();

    super.setUp();
  }

  @Override
  public void setUp()
  {
    // Do nothing - data is setup before the whole class runs
  }

  @Override
  public void afterClassSetup() throws Exception
  {
    super.tearDown();

    super.afterClassSetup();
  }

  @Override
  public void tearDown()
  {
    // Do nothing - data is torn down after the whole class runs
  }
}
