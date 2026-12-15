package com.desktouchpad.uhid;

interface IUhidMouseService {
    void destroy() = 16777114;
    boolean openMouse(String deviceName) = 1;
    void closeMouse() = 2;
    boolean isMouseOpen() = 3;
    void sendReport(int buttons, int dx, int dy, int vScroll, int hScroll) = 4;
    String getLastError() = 5;
    String detectDesktopDirection() = 6;
}
