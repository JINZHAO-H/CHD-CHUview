package cn.classroom.live;

import java.net.URI;
import org.json.JSONObject;

/** Public update feed, independent from any Git hosting account credentials. */
public final class UpdateInfo {
    public final long code;
    public final String version, notes, url, sha256;
    public final int minSdk;
    public UpdateInfo(JSONObject json) throws Exception {
        code=json.getLong("versionCode"); version=json.getString("versionName").trim();
        notes=json.optString("notes", "发现新版本"); url=json.optString("downloadUrl", "");
        sha256=json.optString("sha256", "").toLowerCase(java.util.Locale.ROOT);
        minSdk=json.optInt("minSdk",23);
        if(code<1||version.isEmpty()||minSdk<23)throw new IllegalArgumentException("版本信息格式不正确");
    }
    public boolean newerThan(long installed){return code>installed;}
    public void validateDownload() throws Exception {
        URI uri=new URI(url);
        if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)
            throw new IllegalArgumentException("发布者尚未配置有效的 HTTPS 安装包地址");
        if(!sha256.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("发布者尚未配置安装包 SHA-256 校验值");
    }
}
