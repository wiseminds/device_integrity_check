import 'package:flutter/foundation.dart';

import 'integrity_signal.dart';

/// The result of evaluating every [IntegritySignal] the current platform
/// supports.
///
/// A report separates four outcomes that the 0.x versions of this package
/// conflated into a single `false`:
///
/// * the signal was probed and **fired** — it appears in [detected];
/// * the signal was probed and did **not** fire — it appears in no set;
/// * the signal **could not be probed** — it appears in [unavailable];
/// * the signal **has no meaning on this platform**, such as developer mode on
///   iOS — it appears in [unsupported] and is not probed at all.
///
/// The third case matters. A check that could not run tells you nothing about
/// the device, and treating it as a clean result is how an unnoticed platform
/// bug turns into a silent hole in your defences. Read [unavailable] (or
/// [isComplete]) before acting on the booleans.
@immutable
class IntegrityReport {
  /// Creates a report from the signals that fired, the ones that could not be
  /// probed, and the ones the platform does not support.
  IntegrityReport({
    required Set<IntegritySignal> detected,
    required Set<IntegritySignal> unavailable,
    Set<IntegritySignal> unsupported = const {},
    this.platformVersion,
  })  : detected = Set.unmodifiable(detected),
        unavailable = Set.unmodifiable(unavailable),
        unsupported = Set.unmodifiable(unsupported);

  /// A report in which nothing fired and nothing could be probed.
  ///
  /// Returned on platforms with no implementation at all, such as web and
  /// desktop.
  factory IntegrityReport.unavailable() => IntegrityReport(
        detected: const {},
        unavailable: IntegritySignal.values.toSet(),
      );

  /// Signals that were probed successfully and fired.
  final Set<IntegritySignal> detected;

  /// Signals that could not be probed on this device.
  ///
  /// A signal lands here when the probe failed, or when the plugin has no
  /// implementation on this platform at all (web and desktop).
  final Set<IntegritySignal> unavailable;

  /// Signals that have no meaning on this platform and were not probed.
  ///
  /// For example [IntegritySignal.developerMode] on iOS, which has no
  /// developer options to enable. These do not count against [isComplete]:
  /// there was no question to answer.
  final Set<IntegritySignal> unsupported;

  /// The host OS and version, or `null` if it could not be read.
  final String? platformVersion;

  /// Whether the device shows evidence of root or jailbreak.
  bool get isRooted => detected.contains(IntegritySignal.rooted);

  /// Whether the app is running on an emulator or simulator.
  bool get isEmulator => detected.contains(IntegritySignal.emulator);

  /// Whether developer options are enabled. Android only.
  bool get isDeveloperModeEnabled =>
      detected.contains(IntegritySignal.developerMode);

  /// Whether any signal at all fired.
  ///
  /// Note this includes [IntegritySignal.developerMode], which many apps
  /// tolerate. Prefer reading [detected] and applying your own policy.
  bool get hasAnySignal => detected.isNotEmpty;

  /// Whether every signal this platform supports was probed successfully.
  ///
  /// Signals in [unsupported] are ignored. When this is `false` the booleans
  /// above are answers to a question that was only partly asked.
  bool get isComplete => unavailable.isEmpty;

  @override
  String toString() {
    return 'IntegrityReport(detected: ${_names(detected)}, '
        'unavailable: ${_names(unavailable)}, '
        'unsupported: ${_names(unsupported)}, '
        'platformVersion: $platformVersion)';
  }

  @override
  bool operator ==(Object other) =>
      other is IntegrityReport &&
      setEquals(other.detected, detected) &&
      setEquals(other.unavailable, unavailable) &&
      setEquals(other.unsupported, unsupported) &&
      other.platformVersion == platformVersion;

  @override
  int get hashCode => Object.hash(
        Object.hashAllUnordered(detected),
        Object.hashAllUnordered(unavailable),
        Object.hashAllUnordered(unsupported),
        platformVersion,
      );

  static String _names(Set<IntegritySignal> signals) =>
      signals.isEmpty ? 'none' : signals.map((s) => s.name).join(', ');
}
