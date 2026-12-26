import SwiftUI
import SharedLogic

enum Appearance: String, CaseIterable {
    case system = "System", light = "Light", dark = "Dark"

    var scheme: ColorScheme? {
        switch self {
        case .system: nil
        case .light: .light
        case .dark: .dark
        }
    }
}

enum GridDensity: String, CaseIterable {
    case compact = "Compact", normal = "Normal", large = "Large"

    var columnCount: Int {
        switch self {
        case .compact: 3
        case .normal: 2
        case .large: 1
        }
    }

    var imageHeight: CGFloat {
        switch self {
        case .compact: 110
        case .normal: 150
        case .large: 300
        }
    }
}

private let deviceDefault = -1
private let custom = -2
private let presets = LibraryPalette.shared.presets.map(\.intValue)

struct LibrarySettings: DynamicProperty {
    @Environment(\.colorScheme) private var scheme
    @AppStorage("appearance") var appearance = Appearance.system
    @AppStorage("color") var color = deviceDefault
    @AppStorage("customColor") var customColor = 0xBBDEFB
    @AppStorage("density") var density = GridDensity.normal
    @AppStorage("hideCardName") var hideCardName = false
    @AppStorage("hideDeckName") var hideDeckName = false
    @AppStorage("fullscreenFirst") var fullscreenFirst = false
    @AppStorage("speedUpScanning") var speedUpScanning = false

    var theme: LibraryTheme {
        let dark = scheme == .dark
        if color == deviceDefault {
            guard dark else { return .defaultValue }
            return LibraryTheme(
                background: Color(uiColor: .secondarySystemBackground),
                panel: Color(uiColor: .tertiarySystemBackground)
            )
        }
        let rgb = Int32(color == custom ? customColor : color)
        let palette = LibraryPalette.shared
        return LibraryTheme(
            background: Color(rgb: Int(palette.background(rgb: rgb, dark: dark))),
            panel: Color(rgb: Int(palette.container(rgb: rgb, dark: dark))),
            accent: Color(rgb: Int(palette.accent(rgb: rgb, dark: dark))),
            onAccent: dark ? .black : .white
        )
    }
}

struct LibraryTheme: EnvironmentKey {
    static let defaultValue = LibraryTheme()
    var background: Color?
    var panel = Color(uiColor: .secondarySystemBackground)
    var accent: Color?
    var onAccent = Color.white
}

extension EnvironmentValues {
    var libraryTheme: LibraryTheme {
        get { self[LibraryTheme.self] }
        set { self[LibraryTheme.self] = newValue }
    }
}

private extension Color {
    init(rgb: Int) {
        self.init(
            red: Double(rgb >> 16 & 255) / 255,
            green: Double(rgb >> 8 & 255) / 255,
            blue: Double(rgb & 255) / 255
        )
    }

    var rgb: Int {
        var r: CGFloat = 0, g: CGFloat = 0, b: CGFloat = 0
        UIColor(self).getRed(&r, green: &g, blue: &b, alpha: nil)
        func channel(_ value: CGFloat) -> Int { min(255, max(0, Int((value * 255).rounded()))) }
        return channel(r) << 16 | channel(g) << 8 | channel(b)
    }
}

struct SettingsScreen: View {
    private var settings = LibrarySettings()
    @Environment(\.libraryTheme) private var theme

    var body: some View {
        ScrollView {
            VStack(spacing: 28) {
                section("Customization") {
                    choiceRow("Appearance", choices: Appearance.allCases, selection: settings.$appearance)
                    Divider()
                    colorRow
                    Divider()
                    choiceRow("Density", choices: GridDensity.allCases, selection: settings.$density)
                }
                section("General") {
                    HStack(spacing: 12) {
                        Text("Hide:")
                        Toggle("card name", isOn: settings.$hideCardName)
                        Toggle("deck name", isOn: settings.$hideDeckName)
                    }
                    Divider()
                    Toggle("Fullscreen card view first", isOn: settings.$fullscreenFirst)
                    Divider()
                    Toggle("Speed up scanning", isOn: settings.$speedUpScanning)
                }
                .toggleStyle(CheckboxStyle())
            }
            .padding()
        }
        .libraryBackground(default: Color(uiColor: .systemGroupedBackground))
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.large)
    }

    private func choiceRow<T: RawRepresentable & Hashable>(
        _ title: String, choices: [T], selection: Binding<T>
    ) -> some View where T.RawValue == String {
        HStack(spacing: 8) {
            Text(title)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
                .frame(width: 94, alignment: .leading)
            Picker(title, selection: selection) {
                ForEach(choices, id: \.self) { Text($0.rawValue) }
            }
            .labelsHidden()
            .pickerStyle(.segmented)
        }
    }

    private func section(_ title: String, @ViewBuilder content: () -> some View) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(.secondary)
                .padding(.horizontal)
                .accessibilityAddTraits(.isHeader)
            VStack(alignment: .leading, spacing: 10, content: content)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding()
                .background(
                    theme.background == nil ? Color(uiColor: .secondarySystemGroupedBackground) : theme.panel,
                    in: RoundedRectangle(cornerRadius: 20, style: .continuous)
                )
        }
    }

    private var colorRow: some View {
        HStack(spacing: 8) {
            Text("Color").frame(width: 94, alignment: .leading)
            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 0) {
                        Button { settings.color = deviceDefault } label: {
                            Image(systemName: "iphone")
                                .frame(width: 34, height: 34)
                                .background(Color(uiColor: .tertiarySystemFill), in: Circle())
                                .swatch(selected: settings.color == deviceDefault)
                        }
                        .accessibilityLabel("Device Default")
                        .id(deviceDefault)
                        ForEach(presets, id: \.self) { value in
                            Button { settings.color = value } label: {
                                Circle()
                                    .fill(Color(rgb: value))
                                    .frame(width: 34, height: 34)
                                    .overlay(Circle().stroke(Color.secondary.opacity(0.35)))
                                    .overlay {
                                        if settings.color == value {
                                            Image(systemName: "checkmark").foregroundStyle(.black)
                                        }
                                    }
                                    .swatch(selected: settings.color == value)
                            }
                            .accessibilityLabel(String(format: "#%06X", value))
                            .id(value)
                        }
                        ColorPicker("Custom color", selection: customSelection, supportsOpacity: false)
                            .labelsHidden()
                            .swatch(selected: settings.color == custom)
                            .id(custom)
                    }
                }
                .onAppear { proxy.scrollTo(settings.color, anchor: .center) }
            }
            .buttonStyle(.plain)
        }
    }

    private var customSelection: Binding<Color> {
        Binding(
            get: { Color(rgb: settings.customColor) },
            set: {
                settings.customColor = $0.rgb
                settings.color = custom
            }
        )
    }
}

private extension View {
    func swatch(selected: Bool) -> some View {
        frame(width: 44, height: 44)
            .contentShape(Rectangle())
            .overlay(Circle().strokeBorder(selected ? Color.primary : .clear, lineWidth: 2).allowsHitTesting(false))
            .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

private struct CheckboxStyle: ToggleStyle {
    func makeBody(configuration: Configuration) -> some View {
        Button {
            configuration.isOn.toggle()
        } label: {
            HStack(spacing: 5) {
                Image(systemName: configuration.isOn ? "checkmark.square.fill" : "square")
                    .imageScale(.large)
                    .foregroundStyle(.tint)
                configuration.label
            }
            .frame(minHeight: 36)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityValue(configuration.isOn ? "Checked" : "Unchecked")
    }
}
