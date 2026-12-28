import XCTest
@testable import Galaxios

final class BodyCompositionTests: XCTestCase {

    func testParsesFullWatchBiaPayloadAndClassifiesBodyTypes() {
        let reading = WatchReading([
            "id": "body-1765330000",
            "kind": "body",
            "at": 1_765_330_000.0,
            "fat": 16.5,
            "fatMass": 11.6,
            "muscle": 30.1,
            "musclePct": 43.0,
            "water": 42.0,
            "lean": 58.4,
            "leanPct": 83.4,
            "bmr": 1680.0,
            "impedance": 510.2,
            "phaseAngle": 6.4,
            "weight": 70.0,
            "height": 175.0,
            "bmi": 22.9,
            "age": 25.0,
            "male": 1.0
        ])!

        let analysis = BodyAnalysis(reading: reading)
        XCTAssertNotNil(analysis)
        XCTAssertEqual(analysis?.bmi ?? 0, 22.9, accuracy: 0.05)
        XCTAssertEqual(analysis?.bmiZone, .normal)
        XCTAssertEqual(analysis?.fatZone, .normal)
        XCTAssertEqual(analysis?.muscleZone, .normal)
        XCTAssertEqual(analysis?.waterZone, .normal)
        XCTAssertEqual(analysis?.bodyType, .iShape)
        XCTAssertEqual(analysis?.bmrKcal, 1680)
        XCTAssertEqual(analysis?.impedanceOhm ?? 0, 510.2, accuracy: 0.05)

        let extracted = BodyProfile(reading: reading)
        XCTAssertEqual(extracted, BodyProfile(heightCm: 175, weightKg: 70, isMale: true, age: 25))
    }

    func testBackwardsCompatibleWithLegacyBodyReadingUsingFallbackProfile() {
        let legacy = WatchReading([
            "id": "body-legacy",
            "kind": "body",
            "at": 1_765_330_000.0,
            "fat": 27.0,
            "muscle": 24.0,
            "water": 38.0,
            "lean": 54.0,
            "bmr": 1590.0,
            "weight": 74.0
        ])!
        let fallback = BodyProfile(heightCm: 172, weightKg: 74, isMale: true, age: 28)
        let analysis = BodyAnalysis(reading: legacy, fallbackProfile: fallback)
        XCTAssertNotNil(analysis)
        XCTAssertEqual(analysis?.bodyType, .cShape)
        XCTAssertEqual(analysis?.fatZone, .high)
        XCTAssertEqual(analysis?.bmi ?? 0, 25.0, accuracy: 0.1)
    }

    func testBodyReportPDFWritesNonEmptyFile() throws {
        let reading = WatchReading([
            "id": "body-pdf",
            "kind": "body",
            "at": 1_765_330_000.0,
            "fat": 14.0,
            "muscle": 34.5,
            "musclePct": 47.9,
            "water": 44.0,
            "lean": 61.9,
            "bmr": 1750.0,
            "weight": 72.0,
            "height": 178.0,
            "male": 1.0,
            "age": 26.0
        ])!
        let analysis = try XCTUnwrap(BodyAnalysis(reading: reading))
        XCTAssertEqual(analysis.bodyType, .dShape)
        let url = try XCTUnwrap(BodyReportPDF.write(analysis, watchName: "Galaxy Watch6 Classic"))
        defer { try? FileManager.default.removeItem(at: url) }
        let attrs = try FileManager.default.attributesOfItem(atPath: url.path)
        XCTAssertGreaterThan((attrs[.size] as? Int) ?? 0, 1000)
    }
}
