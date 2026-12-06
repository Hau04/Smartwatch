/*  Copyright (C) 2025 Daniel Giritzer, MSc (giri@nwrk.biz)

    This file is part of Gadgetbridge.

    Gadgetbridge is free software: you can redistribute it and/or modify
    it under the terms of the GNU Affero General Public License as published
    by the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Gadgetbridge is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU Affero General Public License for more details.

    You should have received a copy of the GNU Affero General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>. */
package nodomain.freeyourgadget.gadgetbridge.devices.keepfit;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import androidx.annotation.NonNull;

import android.os.ParcelUuid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import nodomain.freeyourgadget.gadgetbridge.R;
import nodomain.freeyourgadget.gadgetbridge.capabilities.HeartRateCapability;
import nodomain.freeyourgadget.gadgetbridge.devices.DeviceCoordinator.DeviceKind;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDeviceCandidate;

/**
 * Aolon "Huafit GTR Mini" watch (Realtek RTL8763EWE, stock app: JYouPro / Keeprapid).
 *
 * Verified on real hardware via nRF Connect: full GATT table exposes
 *   0x56FF primary service with 0x33F3 (WRITE, "Transport") and 0x33F4 (NOTIFY, "Receiver"),
 *   plus 0xFEF5 (Renesas/Dialog SUOTA firmware update service).
 *
 * TWO hardware quirks are handled here, both confirmed from a real Gadgetbridge log
 * (GATT_CONNECTION_TIMEOUT on 02:42:4B:77:F9:2F while 02:42:4B:77:F9:7A works):
 *
 * 1. The watch is dual mode and exposes TWO independent Bluetooth addresses:
 *    the LE address (xx:xx:xx:xx:xx:7A) advertises 0xFEF5 and carries the KeepFit GATT server,
 *    the Classic BR/EDR address (xx:xx:xx:xx:xx:2F) is a separate device that only offers
 *    Handsfree (0000111e) for call audio and has no GATT server at all.
 *    Android reports the bonded Classic address, Gadgetbridge pre-adds it to the scan list and
 *    tries to connect to it over LE => connectGatt() times out. Therefore candidates without
 *    any advertised (BLE) service UUID are rejected: the Classic side can never work.
 *
 * 2. The watch accepts unencrypted connections only and rejects SMP pairing
 *    (createBond() -> BOND_BONDING -> BOND_NONE, status 1). The vendor app does not bond either.
 *    So bonding style is LAZY: connect first, never ask the user to pair.
 */
public class HuafitGtrMiniCoordinator extends AbstractKeepFitCoordinator {

    private static final Logger LOG = LoggerFactory.getLogger(HuafitGtrMiniCoordinator.class);

    @Override
    public int getDeviceNameResource() {
        return R.string.devicetype_keepfit_huafit_gtr_mini;
    }

    @Override
    protected Pattern getSupportedDeviceName() {
        // Advertised name is exactly "Huafit GTR Mini"; keep it tolerant of firmware renames.
        return Pattern.compile("^(Huafit\\s+)?GTR\\s*Mini$", Pattern.CASE_INSENSITIVE);
    }

    /**
     * Reject the Classic BR/EDR twin of this dual-mode watch.
     *
     * The BLE side always advertises at least 0xFEF5 (SUOTA). The Classic side is only known from
     * SDP (Handsfree) or from the system's bond cache, and connecting to it over LE always ends in
     * GATT_CONNECTION_TIMEOUT.
     */
    @Override
    public boolean supports(@NonNull GBDeviceCandidate candidate) {
        if (!super.supports(candidate)) {
            return false;
        }

        final ParcelUuid[] uuids = candidate.getServiceUuids();
        if (uuids == null || uuids.length == 0) {
            LOG.info("Ignoring candidate {} ({}): no BLE service UUIDs, this is the Classic BR/EDR "
                            + "twin of the watch - use the LE entry that advertises 0xFEF5",
                    candidate.getName(), candidate.getMacAddress());
            return false;
        }

        return true;
    }

    /**
     * The watch refuses SMP bonding; KeepFit works on a plain unencrypted LE link
     * (verified: full GATT table readable while NOT BONDED).
     */
    @Override
    public int getBondingStyle() {
        return BONDING_STYLE_LAZY;
    }

    /**
     * Never propose unbinding: the existing Classic bond is used by the watch for call audio and
     * must be left alone. It is also not the address we connect to.
     */
    @Override
    public boolean suggestUnbindBeforePair() {
        return false;
    }

    @Override
    public boolean supportsWeather(final GBDevice device) {
        return false; // keepfit weather (0x22) untested on this firmware
    }

    @Override
    public boolean supportsManualHeartRateMeasurement(GBDevice device) {
        return true;
    }

    /**
     * Continuous (24 h) heart rate is a firmware feature of this watch, not something that needs
     * custom firmware: the KeepFit driver already sends it with CMD_SET_AUTO_HEART_MODE (0x19),
     * whose time window is settable, so "all day" is just 00:00-23:59.
     */
    @Override
    public List<HeartRateCapability.MeasurementInterval> getHeartRateMeasurementIntervals() {
        return Arrays.asList(
                HeartRateCapability.MeasurementInterval.OFF,
                HeartRateCapability.MeasurementInterval.MINUTES_1,
                HeartRateCapability.MeasurementInterval.MINUTES_5,
                HeartRateCapability.MeasurementInterval.MINUTES_10,
                HeartRateCapability.MeasurementInterval.MINUTES_15,
                HeartRateCapability.MeasurementInterval.MINUTES_30,
                HeartRateCapability.MeasurementInterval.HOUR_1
        );
    }

    @Override
    public int[] getSupportedDeviceSpecificSettings(GBDevice device) {
        return new int[]{
                R.xml.devicesettings_header_time,
                R.xml.devicesettings_timeformat,
                R.xml.devicesettings_heartrate_interval,
                R.xml.devicesettings_autoheartrate,
                R.xml.devicesettings_spo2,
        };
    }

    @Override
    public DeviceKind getDeviceKind(@NonNull GBDevice device) {
        return DeviceKind.WATCH;
    }
}
