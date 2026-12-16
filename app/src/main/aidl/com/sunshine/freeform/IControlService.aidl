// IControlService.aidl
package com.sunshine.freeform;

// Declare any non-default types here with import statements
import com.sunshine.freeform.bean.MotionEventBean;
import com.sunshine.freeform.callback.IOnRotationChangedListener;
import android.view.Surface;
import android.os.IInterface;

interface IControlService {

    boolean init();

    void pressBack(int displayId);

    void touch(in MotionEventBean motionEventBean);

    boolean moveStack(int displayId);

    int getRotation();

    boolean initRotationWatcher(in IOnRotationChangedListener callback);
    boolean execShell(String command);
}