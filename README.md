<div align="center">
	<h1>wave</h1>
	<picture>
		<img src="./resources/demo/demo.png" alt="wave demo">
	</picture>
	<h2>An interactive playground for sound waves made entirely made in Java</h2>
</div>

> [!NOTE]
> `wave` is made using [`jpak`](https://github.com/brandonfglx/jpak), a non-standard package manager. See [Building From Source](#building-from-source) for more information.

## Quick Start
 1. Head to [Releases](https://github.com/brandonfglx/wave/releases/latest) and download the archive that corresponds with your operating system and CPU architecture.
 2. Extract the application from the archive (the file extension will depend on your operating system - i.e. `.app` for macOS, etc.)
 3. (macOS only): Remove the quarantine from the app: `xattr -d com.apple.quarantine wave.app`
 4. Launch the application

Hooray, you have started `wave`! Feel free to mess around with the settings and see what different kinds of sounds (or even music) you can make!

## Building From Source
`wave` utilizes a non-standard project manager, [`jpak`](https://github.com/brandonfglx/jpak). You must first install `jpak` before attempting to build and package `wave`.

Once `jpak` is installed, do the following:
 1. Clone the repository using git
 2. Optional: Call `jpak build` to compile `.class` files or `jpak run` to compile and run `wave`
 3. Package `wave` by calling `jpak pak` (this builds a platform-specific application)
 4. Use your built package

## Features
 - Clip: a singular frequency that can a miriad of wave types (Square, Triangle, Sine, Sawtooth) and other properties
 - Track: a singular timeline that can hold one or more Clips - Clips cannot be stacked on top of each other inside one Track
 - Timeline: a stack of one or more tracks to form a cohesive "master" sound - using multiple Tracks, you can make multiple Clips play at one time
 - Export: export all your tracks to a `wav` file
 - GUI: `wave` includes a GUI interface made in Swing that allows you to play a Project on demand
 - Project Import / Export: import and export your Project and use a text editor to modify the files to your liking (best for quick transitions between tones)

## Technicals
`wave` is composed of two main components:
 1. Audio manager / composer
 2. GUI

Each component has its own functions, but they both together to achieve the following goals:
 - Sound Creation
	- The creation of sound relies on the `javax.sound.sampled` package to directly translate frequencies into a playable sound on your computer. Usually, sounds are present in the form of a `wav` file (basically the purest file type for sound, just like how a `txt` is the purest file type for text) or, more commonly, an `mp3`. In essence, sound is composed of a certain frequency of sound (pitch) played at a certain amplitude (volume). As a result, the results of sounds produced in `wave` are more rudimentary than expected, espcially since it relies on modifying tones at a (relatively) macro scale.
	- Each frequency of sound is stored inside a [`Clip`](./src/net/froglux/wave/sound/Clip.java) object, which is a record that stores the basic information about a clip of sound. Each clip is not useful by itself though, so clips are represented as [`TrackClip`](./src/net/froglux/wave/composer/TrackClip.java)s and are placed inside a [`Track`](./src/net/froglux/wave/composer/Track.java).
	- A [`Track`](./src/net/froglux/wave/composer/Track.java) is used to hold multiple clips that do not intersect with each other on one timeline. Although it may seem unusual to forbid overlapping tracks, it is a neccessary restriction to force the user to stack multiple tracks on top of each other. Instead of fusing the waveforms of two clips together, stacking the tracks means that the audio can be stitched together by addition, reducing complexity.
	- All the `Track`s shown at a time are considered to be in one [`Project`](./src/net/froglux/wave/composer/Project.java). A project consists of the entire workplace that is shown at one time in the GUI.
 - GUI
	- The GUI is split into three main segments: the timeline, the inspector, and the transformer.
	- Timeline: displays all of your tracks and clips (with thumbnails) in one place. The timeline can be zoomed in/out with the buttons on the bottom
	- Inspector: shows the information about a clip if you want to change it numerically instead of eyeballing using the Transformer
	- Transfomrer: a visual way of transforming clips. Use the tools in the toolbar (fade, volume, and trim) to alter the clip and the sound it produces
	- The GUI also gives the user the option to export their project into a `wav` file - under Files in the menubar

## Shortcuts
```
Space: toggle play/pause
Delete / Backspace: delete selected clip
V: set the timeline tool to the pointer
B: set the timeline tool to the snipper
```

## License
`wave` is licensed under [GNU General Public License Version 3](./LICENSE).
