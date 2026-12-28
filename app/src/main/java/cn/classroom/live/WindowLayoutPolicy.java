package cn.classroom.live;

/** Decisions use the available app window, including split-screen, rather than display pixels. */
final class WindowLayoutPolicy {
    static boolean useTwoPanes(int widthDp,int heightDp){return widthDp>=840&&heightDp>=400;}
    static int playerHeight(int widthDp,int contentHeightDp,boolean twoPanes){
        int width=twoPanes?(int)(widthDp*.60f):widthDp;
        int limit=twoPanes?contentHeightDp-32:(int)(contentHeightDp*.45f);
        return Math.max(48,Math.min((int)(Math.max(1,width-32)*9f/16f),Math.max(48,limit)));
    }
    static int chooserWidth(int windowWidthDp){return Math.min(640,Math.max(1,windowWidthDp));}
    static int chooserHeight(int windowHeightDp){return Math.max(1,Math.min(900,(int)(windowHeightDp*.88f)));}
}
