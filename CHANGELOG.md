Upcoming features:
 - Project import / export - using a single file, the user can import values into `wave` to be parsed and played.
 - Performance, responsiveness, and clean up - address issues with `wave` that can improve performance, increase GUI responsiveness, and clean up code.

# Release v0.0.1
What's new:
 - Clip: a singular frequency that can a miriad of wave types (Square, Triangle, Sine, Sawtooth) and other properties
 - Track: a singular timeline that can hold one or more Clips - Clips cannot be stacked on top of each other inside one Track
 - Timeline: a stack of one or more tracks to form a cohesive "master" sound - using multiple Tracks, you can make multiple Clips play at one time
 - Export: export all your tracks to a `wav` file
 - GUI: `wave` includes a GUI interface made in Swing that allows you to play a Project on demand
 - Project Import / Export: import and export your Project and use a text editor to modify the files to your liking (best for quick transitions between tones)

Dev Notes:
This release came much later than expected (I'm still cutting it close to the time needed this week, so I'm rushing to get wave shipped in time), but I think I've gotten it to a point where it is somewhat usable. During development, the most annoying aspect of this project is the amount of GUI shenanigans I had to deal with especially when making the timeline inside Swing. The amount of boilerplate is something I do not miss when I code in Rust, but making GUIs in non-web languages are always a pain. Anyways, I also had to learn the basics of sound and how it can be played in Java. Before this project, I used purely downloaded files or exported sounds from a more established sound program like Audacity or GarageBand, but now I understand how these programs work, which is quite satisfying looking back on things. Anyways, I'm hoping I can finish up a project importer and exporter so that I can try to get some actual music made with `wave`. For now, I hope this release can satisfy the minimum requirements of the reviewers!