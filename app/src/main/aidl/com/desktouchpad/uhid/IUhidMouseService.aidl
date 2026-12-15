package com.desktouchpad.uhid;

interface IUhidMouseService {
    void destroy() = 16777114;
    boolean openMouse(String deviceName);
    void closeMouse();
    boolean isMouseOpen();
    void sendReport(int buttons, int dx, int dy, int vScroll, int hScroll);
    String getLastError();
}
