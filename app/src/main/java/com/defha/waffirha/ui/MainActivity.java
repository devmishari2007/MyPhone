package com.defha.waffirha.ui;

/**
 * Entry point. All behaviour lives in the layered superclasses, split by
 * concern so each file stays readable:
 *
 *   UiBaseActivity        theme, view factories, icons, lifecycle
 *   ShellActivity         top bar, bottom nav, drawer, credits
 *   HomeDataActivity      home tab, app list, protection toggle
 *   SystemStorageActivity system shortcuts, storage screen
 *   DeviceEvalActivity    device info, phone evaluation
 *   SheetsActivity        per-app settings, profiles, backup, appearance
 */
public class MainActivity extends SheetsActivity {
}
