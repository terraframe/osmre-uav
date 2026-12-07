package gov.geoplatform.uasdm;

import org.junit.runner.RunWith;

/**
 * Base class for tests which run in the Spring test context. Both annotations
 * are inherited, so subclasses need neither of them.
 *
 * @see SpringTestConfiguration
 */
@SpringTestConfiguration
@RunWith(SpringInstanceTestClassRunner.class)
public abstract class AbstractSpringTest
{
}
