import SwiftUI
import UIKit
import AVKit

struct GuideStepItem: Identifiable {
    let id: String
    let title: String
    let caption: String
    let resourceName: String
}

struct UsageGuideMediaSection: View {
    @State private var player: AVPlayer?
    @State private var showFullGuideModal: Bool = false

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    private let chapters: [(String, Double)] = [
        ("0:00 Setup", 0),
        ("0:05 CalABLE 3M", 5),
        ("0:10 DNS & AI", 10),
        ("0:15 Tamper Seal", 15),
        ("0:20 Code Vault", 20)
    ]

    private let guideSteps: [GuideStepItem] = [
        GuideStepItem(
            id: "1",
            title: "1. Dual PINs & OS Permissions",
            caption: "Set separate Vault Master & In-App PINs and grant location & DNS shield permissions.",
            resourceName: "img_guide_setup_shield"
        ),
        GuideStepItem(
            id: "2",
            title: "2. Recurring 3-Month CalABLE & Bank Unit",
            caption: "Both Capital One/Chime/Banks and CalABLE/TreasuryDirect stay locked on recurring 3-month cycles.",
            resourceName: "img_guide_calable_six_month"
        ),
        GuideStepItem(
            id: "3",
            title: "3. Automatic Portal & Habit Protection",
            caption: "Blocks banking logins and AI Studio URLs while keeping Wikipedia, YouTube & Google Search fast.",
            resourceName: "img_guide_habit_learning"
        ),
        GuideStepItem(
            id: "4",
            title: "4. Live FDIC & Wikidata Internet Explorer",
            caption: "Syncs verified financial institutions live from public bank registries.",
            resourceName: "img_guide_internet_explorer"
        ),
        GuideStepItem(
            id: "5",
            title: "5. All-Files Vault, 2.5 GB Store & Diagnostics",
            caption: "Inspect bundled code with SHA-256 verification and export live protection JSON snapshots.",
            resourceName: "img_guide_apk_code_diagnostics"
        )
    ]

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Image(systemName: "play.rectangle.on.rectangle.fill")
                    .foregroundColor(gold)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Pictures, Video Guide & How-to-Use")
                        .font(.headline)
                        .foregroundColor(.white)
                    Text("Bundled 25-sec walkthrough & 5 step pictures inside IPA")
                        .font(.caption)
                        .foregroundColor(.gray)
                }
                Spacer()
                Button("Full Guide") {
                    showFullGuideModal = true
                }
                .font(.caption.bold())
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(gold.opacity(0.2))
                .foregroundColor(gold)
                .cornerRadius(8)
            }

            if let player {
                VideoPlayer(player: player)
                    .frame(height: 190)
                    .cornerRadius(14)

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(chapters, id: \.0) { label, sec in
                            Button(label) {
                                let target = CMTime(seconds: sec, preferredTimescale: 600)
                                player.seek(to: target)
                                player.play()
                            }
                            .font(.caption2.bold())
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(emerald.opacity(0.18))
                            .foregroundColor(emerald)
                            .cornerRadius(8)
                        }
                    }
                }
            } else {
                Text("25-Second MP4 Video Walkthrough ready when packaged via pack_all_code_into_ipa.py.")
                    .font(.caption)
                    .foregroundColor(.gray)
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(guideSteps) { step in
                        VStack(alignment: .leading, spacing: 6) {
                            if let uiImg = loadBundleImage(named: step.resourceName) {
                                Image(uiImage: uiImg)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(width: 210, height: 115)
                                    .clipped()
                                    .cornerRadius(10)
                            }
                            Text(step.title)
                                .font(.caption.bold())
                                .foregroundColor(.white)
                            Text(step.caption)
                                .font(.caption2)
                                .foregroundColor(.gray)
                                .lineLimit(3)
                        }
                        .frame(width: 210, alignment: .leading)
                        .padding(10)
                        .background(Color.black.opacity(0.25))
                        .cornerRadius(12)
                    }
                }
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
        .onAppear {
            if player == nil, let url = loadGuideVideoUrl() {
                player = AVPlayer(url: url)
            }
        }
        .sheet(isPresented: $showFullGuideModal) {
            NavigationView {
                List(guideSteps) { step in
                    VStack(alignment: .leading, spacing: 8) {
                        if let uiImg = loadBundleImage(named: step.resourceName) {
                            Image(uiImage: uiImg)
                                .resizable()
                                .scaledToFit()
                                .cornerRadius(10)
                        }
                        Text(step.title).font(.headline)
                        Text(step.caption).font(.subheadline).foregroundColor(.secondary)
                    }
                    .padding(.vertical, 6)
                }
                .navigationTitle("How to Use VaultLock")
                .navigationBarItems(trailing: Button("Done") { showFullGuideModal = false })
            }
        }
    }

    private func loadGuideVideoUrl() -> URL? {
        if let u = Bundle.main.url(forResource: "vaultlock_usage_guide", withExtension: "mp4") {
            return u
        }
        let fallback = Bundle.main.bundleURL.appendingPathComponent("AllProjectCode/android_res/raw/vaultlock_usage_guide.mp4")
        return FileManager.default.fileExists(atPath: fallback.path) ? fallback : nil
    }

    private func loadBundleImage(named name: String) -> UIImage? {
        if let u = Bundle.main.url(forResource: name, withExtension: "jpg"),
           let img = UIImage(contentsOfFile: u.path) {
            return img
        }
        let fallback = Bundle.main.bundleURL.appendingPathComponent("AllProjectCode/android_res/drawable/\(name).jpg")
        return UIImage(contentsOfFile: fallback.path)
    }
}
