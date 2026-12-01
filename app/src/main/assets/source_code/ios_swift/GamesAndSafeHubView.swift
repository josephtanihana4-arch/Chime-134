import SwiftUI

struct GamesAndSafeHubView: View {
    @EnvironmentObject var securityManager: SecurityManager
    @Environment(\.openURL) private var openURL

    @State private var selectedGame: Int = 0
    @State private var safeBrowserInput: String = "https://en.wikipedia.org"
    @State private var browserCheckMessage: String?

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let crimson = Color(red: 220/255, green: 38/255, blue: 38/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)
    private let darkBg = Color(red: 10/255, green: 15/255, blue: 25/255)

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                // Safe Browser Launcher (Gated by WebBlockFilter)
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Image(systemName: "safari.fill").foregroundColor(emerald)
                        Text("Safe Research Browser Redirect")
                            .font(.headline)
                            .foregroundColor(.white)
                    }
                    Text("Opens ChatGPT, Claude, Resume.io & 20,000 AI resume/cover-letter sites plus Wikipedia & Google Search at 100% Wi-Fi/5G speed while strictly blocking 20,000 banks, Capital One, Chime, CalABLE & AI Studio.")
                        .font(.caption)
                        .foregroundColor(.gray)

                    HStack {
                        TextField("Enter research URL...", text: $safeBrowserInput)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                            .padding(10)
                            .background(Color.black.opacity(0.25))
                            .cornerRadius(10)
                            .foregroundColor(.white)
                        Button("Open") {
                            openGuardedUrl()
                        }
                        .font(.subheadline.bold())
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(emerald)
                        .foregroundColor(.black)
                        .cornerRadius(10)
                    }
                    if let browserCheckMessage {
                        Text(browserCheckMessage)
                            .font(.caption)
                            .foregroundColor(browserCheckMessage.contains("BLOCKED") ? crimson : emerald)
                    }
                }
                .padding()
                .background(cardBg)
                .cornerRadius(18)

                // Game Selector
                Picker("Focus Game", selection: $selectedGame) {
                    Text("Reflex Trainer").tag(0)
                    Text("Memory Grid").tag(1)
                }
                .pickerStyle(.segmented)

                if selectedGame == 0 {
                    ReflexTrainerCard()
                } else {
                    MemoryGridCard()
                }
            }
            .padding()
        }
        .background(darkBg.edgesIgnoringSafeArea(.all))
    }

    private func openGuardedUrl() {
        let trimmed = safeBrowserInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let calAbleActive = securityManager.isCalAbleGovSavingsBlockerEnabled || securityManager.hasActiveCalAbleThreeMonthLock
        if let reason = WebBlockFilter.matchBlockReason(
            trimmed,
            blockAi: securityManager.isAiStudioWebBlockerEnabled,
            blockBanking: securityManager.isOnlineBankingWebBlockerEnabled,
            blockCalAble: calAbleActive,
            customRules: securityManager.allCustomRuleSet
        ) {
            securityManager.recordDnsCheck(urlOrDomain: trimmed, blocked: true)
            browserCheckMessage = "BLOCKED (\(reason.rawValue)): \(trimmed)"
            return
        }
        securityManager.recordDnsCheck(urlOrDomain: trimmed, blocked: false)
        let urlString = trimmed.contains("://") ? trimmed : "https://\(trimmed)"
        if let url = URL(string: urlString) {
            browserCheckMessage = "Allowed safe site — opening \(urlString)"
            openURL(url)
        }
    }
}

private struct ReflexTrainerCard: View {
    @State private var activeCell: Int = Int.random(in: 0..<9)
    @State private var score: Int = 0
    @State private var bestScore: Int = 0

    private let gold = Color(red: 212/255, green: 175/255, blue: 55/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    var body: some View {
        VStack(spacing: 14) {
            HStack {
                Text("Reflex Trainer")
                    .font(.headline)
                    .foregroundColor(.white)
                Spacer()
                Text("Score: \(score) • Best: \(bestScore)")
                    .font(.caption.bold())
                    .foregroundColor(gold)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                ForEach(0..<9, id: \.self) { idx in
                    Button {
                        if idx == activeCell {
                            score += 1
                            bestScore = max(bestScore, score)
                            activeCell = Int.random(in: 0..<9)
                        } else {
                            score = 0
                        }
                    } label: {
                        RoundedRectangle(cornerRadius: 12)
                            .fill(idx == activeCell ? gold : Color.white.opacity(0.08))
                            .frame(height: 76)
                            .overlay(
                                Image(systemName: idx == activeCell ? "bolt.fill" : "circle")
                                    .foregroundColor(idx == activeCell ? .black : .gray)
                                    .font(.title2)
                            )
                    }
                }
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
    }
}

private struct MemoryGridCard: View {
    @State private var sequence: [Int] = [0, 4, 8]
    @State private var userStep: Int = 0
    @State private var statusText: String = "Tap highlighted cells in order (Round 1)"
    @State private var highlightedIndex: Int? = nil

    private let emerald = Color(red: 16/255, green: 185/255, blue: 129/255)
    private let cardBg = Color(red: 18/255, green: 24/255, blue: 38/255)

    var body: some View {
        VStack(spacing: 14) {
            HStack {
                Text("Memory Sequence Grid")
                    .font(.headline)
                    .foregroundColor(.white)
                Spacer()
                Button("Replay Pattern") {
                    playSequence()
                }
                .font(.caption.bold())
                .foregroundColor(emerald)
            }
            Text(statusText)
                .font(.caption)
                .foregroundColor(.gray)

            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 10), count: 3), spacing: 10) {
                ForEach(0..<9, id: \.self) { idx in
                    Button {
                        handleTap(idx)
                    } label: {
                        RoundedRectangle(cornerRadius: 12)
                            .fill(highlightedIndex == idx ? emerald : Color.white.opacity(0.08))
                            .frame(height: 76)
                    }
                }
            }
        }
        .padding()
        .background(cardBg)
        .cornerRadius(18)
        .onAppear { playSequence() }
    }

    private func playSequence() {
        userStep = 0
        for (i, cell) in sequence.enumerated() {
            DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * 0.45) {
                highlightedIndex = cell
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + Double(i) * 0.45 + 0.3) {
                highlightedIndex = nil
            }
        }
    }

    private func handleTap(_ idx: Int) {
        guard userStep < sequence.count else { return }
        if idx == sequence[userStep] {
            userStep += 1
            if userStep == sequence.count {
                sequence.append(Int.random(in: 0..<9))
                statusText = "Correct! Next round length: \(sequence.count)"
                playSequence()
            }
        } else {
            sequence = [Int.random(in: 0..<9), Int.random(in: 0..<9), Int.random(in: 0..<9)]
            statusText = "Reset — try the new 3-step sequence."
            playSequence()
        }
    }
}
