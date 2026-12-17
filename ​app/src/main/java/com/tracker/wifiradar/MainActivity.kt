<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical"
    android:background="#0D1117"
    android:padding="14dp">

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="📡 Wi-Fi Radar &amp; Hotspot Pro"
        android:textColor="#58A6FF"
        android:textSize="20sp"
        android:textStyle="bold" />

    <TextView
        android:id="@+id/tvStatus"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="4dp"
        android:text="Status: Ready"
        android:textColor="#8B949E"
        android:textSize="12sp" />

    <!-- ৩টি নেভিগেশন ট্যাব -->
    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:layout_marginTop="10dp">

        <Button
            android:id="@+id/tabRadar"
            android:layout_width="0dp"
            android:layout_height="40dp"
            android:layout_weight="1"
            android:text="Radar"
            android:textSize="12sp"
            android:background="#1F6FEB"
            android:textColor="#FFFFFF" />

        <Button
            android:id="@+id/tabHotspot"
            android:layout_width="0dp"
            android:layout_height="40dp"
            android:layout_weight="1"
            android:layout_marginStart="6dp"
            android:text="Hotspot IP"
            android:textSize="12sp"
            android:background="#21262D"
            android:textColor="#C9D1D9" />

        <Button
            android:id="@+id/tabShare"
            android:layout_width="0dp"
            android:layout_height="40dp"
            android:layout_weight="1"
            android:layout_marginStart="6dp"
            android:text="File Share"
            android:textSize="12sp"
            android:background="#21262D"
            android:textColor="#C9D1D9" />
    </LinearLayout>

    <!-- ট্যাব ১: Wi-Fi Radar -->
    <LinearLayout
        android:id="@+id/layoutRadar"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:layout_marginTop="10dp">

        <Button
            android:id="@+id/btnScanRadar"
            android:layout_width="match_parent"
            android:layout_height="44dp"
            android:text="Scan Nearby Wi-Fi Signals"
            android:background="#238636"
            android:textColor="#FFFFFF" />

        <ListView
            android:id="@+id/lvRadar"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:layout_marginTop="8dp"
            android:divider="#30363D"
            android:dividerHeight="1dp" />
    </LinearLayout>

    <!-- ট্যাব ২: Hotspot IP & Port Scanner -->
    <LinearLayout
        android:id="@+id/layoutHotspot"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:visibility="gone"
        android:layout_marginTop="10dp">

        <Button
            android:id="@+id/btnScanHotspot"
            android:layout_width="match_parent"
            android:layout_height="44dp"
            android:text="Scan Connected IPs &amp; Open Ports"
            android:background="#1F6FEB"
            android:textColor="#FFFFFF" />

        <ListView
            android:id="@+id/lvHotspot"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:layout_marginTop="8dp"
            android:divider="#30363D"
            android:dividerHeight="1dp" />
    </LinearLayout>

    <!-- ট্যাব ৩: Offline File Share & Chat Server -->
    <LinearLayout
        android:id="@+id/layoutShare"
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical"
        android:visibility="gone"
        android:layout_marginTop="10dp">

        <Button
            android:id="@+id/btnToggleServer"
            android:layout_width="match_parent"
            android:layout_height="44dp"
            android:text="Start Offline Web Server (Port 8080)"
            android:background="#238636"
            android:textColor="#FFFFFF" />

        <Button
            android:id="@+id/btnPickFile"
            android:layout_width="match_parent"
            android:layout_height="44dp"
            android:layout_marginTop="6dp"
            android:text="Select File to Share"
            android:background="#30363D"
            android:textColor="#FFFFFF" />

        <TextView
            android:id="@+id/tvServerInfo"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="10dp"
            android:background="#161B22"
            android:padding="12dp"
            android:text="Server Stopped. Turn on Hotspot, pick a file, and start server."
            android:textColor="#58A6FF"
            android:textSize="13sp" />

        <TextView
            android:id="@+id/tvIncomingMessages"
            android:layout_width="match_parent"
            android:layout_height="0dp"
            android:layout_weight="1"
            android:layout_marginTop="10dp"
            android:background="#161B22"
            android:padding="12dp"
            android:text="Incoming Messages:\n---"
            android:textColor="#C9D1D9"
            android:textSize="13sp" />
    </LinearLayout>

</LinearLayout>
