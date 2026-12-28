package cn.classroom.live;

import android.content.res.AssetManager;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Local data layer: the original classroom catalogue and its stream URL rule. */
public final class RoomRepository {
    public static String canonicalRoom(String room){
        if("wxw2409".equalsIgnoreCase(room))return "wx2409";
        if("wxw2510".equalsIgnoreCase(room))return "wx2510";
        return room;
    }
    static void addCamera(TreeMap<String,List<Integer>> rooms,String room,int camera){
        String key=canonicalRoom(room);List<Integer> cameras=rooms.get(key);
        if(cameras==null){cameras=new ArrayList<>();rooms.put(key,cameras);}
        if(!cameras.contains(camera))cameras.add(camera);
        Collections.sort(cameras);
    }
    static int migratedCamera(String oldRoom,int index,Map<String,List<Integer>> rooms){
        if(oldRoom.equals(canonicalRoom(oldRoom)))return index;
        // These aliases each held one camera in versions through 1.0.9.
        int camera="wxw2409".equalsIgnoreCase(oldRoom)?1094:1136;
        List<Integer> cameras=rooms.get(canonicalRoom(oldRoom));
        int found=cameras==null?-1:cameras.indexOf(camera);return found<0?index:found;
    }
    public TreeMap<String,List<Integer>> load(AssetManager assets) throws Exception {
        TreeMap<String,List<Integer>> rooms=new TreeMap<>();
        for(String file:new String[]{"wh.json","wm.json","wt.json","wx.json"}) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=assets.open(file)) {
                byte[] buf=new byte[4096]; int n;
                while((n=in.read(buf))!=-1)bytes.write(buf,0,n);
            }
            JSONArray data=new JSONArray(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
            for(int i=0;i<data.length();i++) {
                JSONObject item=data.getJSONObject(i); String room=item.getString("text"); int cam=item.getInt("name");
                addCamera(rooms,room,cam);
            }
        }
        for(List<Integer> cams:rooms.values())Collections.sort(cams);
        return rooms;
    }
    public static String streamUrl(int camera) {
        return String.format(Locale.ROOT,"https://nmedia.chd.edu.cn:32001/nmserv/59.74.136.77:32003/live/6101120000132000%04d/1599664/live.flv",camera);
    }
}
