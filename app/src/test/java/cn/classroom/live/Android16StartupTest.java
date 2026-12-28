package cn.classroom.live;
import org.robolectric.annotation.Config;
/** Same startup regressions with the Android 16 framework used by the reported tablet. */
@Config(sdk=36,qualifiers="sw800dp-w1280dp-h800dp-land")
public class Android16StartupTest extends StartupCompatibilityTest {}
