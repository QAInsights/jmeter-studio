# JMeter Studio

A modern, extensible theme engine for Apache JMeter featuring both dark and light themes with custom icon sets.

![JMeter Studio](./images/JMeter-Studio.png)

## Features

- **Aura Dark Theme**: A sleek dark theme with purple accents for comfortable low-light usage
- **Aura Light Theme**: A clean light theme with purple accents for bright environments
- **More Free Themes**: Catppuccin, Claude Code, Tokyo Night, Synthwave '84, Nord, Dracula and others
- **Custom Icon Sets**: Professionally designed icons for both themes
- **Seamless Integration**: Works as a JMeter plugin with easy theme switching
- **Persistent Preferences**: Your theme choice is saved across JMeter sessions
- **Works with Feather Wand**: [Feather Wand](https://github.com/QAInsights/jmeter-ai) Enhanced UI includes these themes under **Appearance**. While Enhanced UI is on, it controls the JMeter theme and JMeter Studio steps aside.

## Requirements

- Apache JMeter 5.6.3 or later
- Java 17 or later

## Installation

### Manual Installation

1. Download the latest `jmeter-studio-oss-1.0.0-SNAPSHOT.jar` from the releases page
2. Copy the JAR file to your JMeter installation's `lib/ext` directory:
   ```
   C:\Users\<username>\tools\apache-jmeter-5.6.3\lib\ext\
   ```
3. Copy the required dependencies to your JMeter `lib` directory:
   - `flatlaf-3.5.4.jar`
   - `gson-2.11.0.jar`
4. Restart JMeter

### Building from Source

```bash
# Clone the repository
git clone https://github.com/QAInsights/jmeter-studio.git
cd jmeter-studio

# Build the project
mvn clean package -DskipTests

# The plugin JAR will be available at:
# oss/target/jmeter-studio-oss-1.0.0-SNAPSHOT.jar
```

### Selecting a Theme

1. Open JMeter
2. Go to **Options** → **JMeter Studio**
3. Select your desired theme (e.g., **Aura Dark**, **Aura Light**, etc.)
4. The theme is applied immediately. You do not need to restart JMeter.

When Feather Wand Enhanced UI is on, this menu is hidden. Choose a theme in **Enhanced UI** → **Appearance** instead.

### Switching Back to Default

1. Go to **Options** → **JMeter Studio** → **Restore Default**
2. The original JMeter Look and Feel will be restored immediately.

### Building

```bash
# Compile and package
mvn clean package

# Run tests
mvn test

# Install to local repository
mvn install
```
## Acknowledgments

- Built with [FlatLaf](https://www.formdev.com/flatlaf/) - Modern Look and Feel for Java Swing
- Icons designed specifically for the Aura Theme
- Inspired by the JMeter community's need for modern UI themes

---

Made with ❤️ by QAInsights
