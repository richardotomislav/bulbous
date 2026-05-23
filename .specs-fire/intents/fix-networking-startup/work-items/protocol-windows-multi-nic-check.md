# Work Item: protocol-windows-multi-nic-check

## Description
Verify that the `UdpSocket` implementation for Windows (Desktop) correctly enumerates all network interfaces and sends broadcasts on all of them. This is crucial for reliable discovery on systems with multiple adapters (e.g., Ethernet + Wi-Fi).

## Acceptance Criteria
- [ ] Inspect `UdpSocket` implementation in `desktopMain`.
- [ ] If not already present, implement multi-NIC broadcast logic using `java.net.NetworkInterface`.
- [ ] Verify that broadcast discovery works even when multiple active network adapters are present.

## Complexity
Medium

## Mode
Confirm
