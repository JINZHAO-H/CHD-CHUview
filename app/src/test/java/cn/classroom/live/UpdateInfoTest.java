package cn.classroom.live;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class UpdateInfoTest {
    private JSONObject data() throws Exception {return new JSONObject().put("versionCode",4).put("versionName","1.0.1").put("minSdk",23).put("downloadUrl","https://gitee.com/example.apk").put("sha256","a".repeat(64));}
    @Test public void comparesInternalCodeInsteadOfDisplayVersion() throws Exception {
        UpdateInfo info=new UpdateInfo(data().put("versionName","1.0.0"));assertTrue(info.newerThan(3));assertFalse(info.newerThan(4));assertFalse(info.newerThan(5));
    }
    @Test public void validDownloadIsAccepted() throws Exception {new UpdateInfo(data()).validateDownload();}
    @Test public void currentFeedMayHaveNoDownloadUntilFirstRelease() throws Exception {UpdateInfo info=new UpdateInfo(data().put("versionCode",3).put("downloadUrl","").put("sha256",""));assertFalse(info.newerThan(3));}
    @Test(expected=IllegalArgumentException.class) public void rejectsHttp() throws Exception {new UpdateInfo(data().put("downloadUrl","http://gitee.com/a.apk")).validateDownload();}
    @Test(expected=IllegalArgumentException.class) public void rejectsMissingChecksum() throws Exception {new UpdateInfo(data().put("sha256","bad")).validateDownload();}
    @Test(expected=IllegalArgumentException.class) public void rejectsInvalidVersion() throws Exception {new UpdateInfo(data().put("versionCode",0));}
    @Test(expected=IllegalArgumentException.class) public void rejectsUrlCredentials() throws Exception {new UpdateInfo(data().put("downloadUrl","https://name:password@gitee.com/a.apk")).validateDownload();}
}
