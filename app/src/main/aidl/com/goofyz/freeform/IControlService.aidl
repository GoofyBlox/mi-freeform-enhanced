// IControlService.aidl
package com.goofyz.freeform;

// Declare any non-default types here with import statements
import com.goofyz.freeform.bean.MotionEventBean;
import com.goofyz.freeform.callback.IOnRotationChangedListener;
import com.goofyz.freeform.callback.IAppRunningListener;
import android.view.MotionEvent;

interface IControlService {
    boolean init();
    void pressBack(int displayId);
    void touch(in MotionEventBean motionEventBean);
    boolean moveStack(int displayId);
    boolean execShell(String command, boolean useRoot);
}