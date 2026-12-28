package cn.classroom.live;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class RoomMergeTest {
    @Test public void existingRoomReceivesAliasCameraWithoutDuplicates(){TreeMap<String,List<Integer>> rooms=new TreeMap<>();RoomRepository.addCamera(rooms,"wx2409",1093);RoomRepository.addCamera(rooms,"wxw2409",1094);RoomRepository.addCamera(rooms,"wxw2409",1093);assertEquals(1,rooms.size());assertEquals(Arrays.asList(1093,1094),rooms.get("wx2409"));}
    @Test public void aliasWithoutExistingRoomCreatesCorrectRoom(){TreeMap<String,List<Integer>> rooms=new TreeMap<>();RoomRepository.addCamera(rooms,"wxw2510",1136);assertEquals(Collections.singletonList(1136),rooms.get("wx2510"));assertFalse(rooms.containsKey("wxw2510"));}
    @Test public void migrationKeepsPreviouslySelectedPhysicalCamera(){TreeMap<String,List<Integer>> rooms=new TreeMap<>();RoomRepository.addCamera(rooms,"wx2409",1093);RoomRepository.addCamera(rooms,"wxw2409",1094);assertEquals(1,RoomRepository.migratedCamera("wxw2409",0,rooms));assertEquals(0,RoomRepository.migratedCamera("wx2409",0,rooms));}
}
