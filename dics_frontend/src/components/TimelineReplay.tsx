import { useEffect, useState, useRef } from 'react';
import { Play, Pause, SkipForward, RotateCcw } from 'lucide-react';
import type { Device } from '../types';

interface TimelineEvent {
  timestamp: Date;
  device: Device;
  eventType: 'discovered' | 'updated' | 'blockchain_confirmed';
}

interface TimelineReplayProps {
  devices: Device[];
  onDeviceHighlight?: (device: Device | null) => void;
  speed?: number; // Events per second
}

export function TimelineReplay({ 
  devices, 
  onDeviceHighlight,
  speed = 2 
}: TimelineReplayProps) {
  const [isPlaying, setIsPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState<Date | null>(null);
  const [events, setEvents] = useState<TimelineEvent[]>([]);
  const [currentEventIndex, setCurrentEventIndex] = useState(0);
  const intervalRef = useRef<NodeJS.Timeout | null>(null);

  // Prepare timeline events from devices
  useEffect(() => {
    const timelineEvents: TimelineEvent[] = [];

    devices.forEach((device) => {
      // Discovery event
      if (device.firstSeen) {
        timelineEvents.push({
          timestamp: new Date(device.firstSeen),
          device,
          eventType: 'discovered',
        });
      }

      // Update event
      if (device.lastSeen) {
        timelineEvents.push({
          timestamp: new Date(device.lastSeen),
          device,
          eventType: 'updated',
        });
      }

      // Blockchain confirmation (if available)
      if (device.blockchainStatus === 'confirmed') {
        // Use lastSeen as proxy for blockchain confirmation time
        timelineEvents.push({
          timestamp: device.lastSeen ? new Date(device.lastSeen) : new Date(),
          device,
          eventType: 'blockchain_confirmed',
        });
      }
    });

    // Sort by timestamp
    timelineEvents.sort((a, b) => a.timestamp.getTime() - b.timestamp.getTime());
    setEvents(timelineEvents);

    if (timelineEvents.length > 0) {
      setCurrentTime(timelineEvents[0].timestamp);
    }
  }, [devices]);

  // Playback logic
  useEffect(() => {
    if (!isPlaying || events.length === 0) {
      if (intervalRef.current) {
        clearInterval(intervalRef.current);
        intervalRef.current = null;
      }
      return;
    }

    const interval = 1000 / speed; // milliseconds between events

    intervalRef.current = setInterval(() => {
      setCurrentEventIndex((prev) => {
        if (prev >= events.length - 1) {
          setIsPlaying(false);
          return prev;
        }
        const nextIndex = prev + 1;
        const nextEvent = events[nextIndex];
        setCurrentTime(nextEvent.timestamp);
        
        // Highlight device
        if (onDeviceHighlight) {
          onDeviceHighlight(nextEvent.device);
          // Unhighlight after a short delay
          setTimeout(() => {
            if (onDeviceHighlight) {
              onDeviceHighlight(null);
            }
          }, 500);
        }
        
        return nextIndex;
      });
    }, interval);

    return () => {
      if (intervalRef.current) {
        clearInterval(intervalRef.current);
        intervalRef.current = null;
      }
    };
  }, [isPlaying, events, speed, onDeviceHighlight]);

  const handlePlay = () => {
    if (currentEventIndex >= events.length - 1) {
      // Reset to beginning
      setCurrentEventIndex(0);
      setCurrentTime(events[0]?.timestamp || null);
    }
    setIsPlaying(true);
  };

  const handlePause = () => {
    setIsPlaying(false);
  };

  const handleReset = () => {
    setIsPlaying(false);
    setCurrentEventIndex(0);
    setCurrentTime(events[0]?.timestamp || null);
    if (onDeviceHighlight) {
      onDeviceHighlight(null);
    }
  };

  const handleSkip = () => {
    if (currentEventIndex < events.length - 1) {
      const nextIndex = currentEventIndex + 1;
      setCurrentEventIndex(nextIndex);
      setCurrentTime(events[nextIndex].timestamp);
      if (onDeviceHighlight) {
        onDeviceHighlight(events[nextIndex].device);
      }
    }
  };

  if (events.length === 0) {
    return (
      <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
        <div className="text-gray-400 text-center text-sm">No timeline events available</div>
      </div>
    );
  }

  const progress = events.length > 0 ? (currentEventIndex / (events.length - 1)) * 100 : 0;
  const currentEvent = events[currentEventIndex];

  return (
    <div className="bg-dark-surface border border-dark-border rounded-lg p-4">
      <div className="flex items-center justify-between mb-4">
        <h3 className="text-sm font-semibold text-white">Timeline Replay</h3>
        <div className="text-xs text-gray-400">
          {currentEventIndex + 1} / {events.length} events
        </div>
      </div>

      {/* Progress Bar */}
      <div className="w-full bg-dark-bg rounded-full h-2 mb-4">
        <div
          className="bg-blue-600 h-2 rounded-full transition-all duration-300"
          style={{ width: `${progress}%` }}
        />
      </div>

      {/* Current Event Info */}
      {currentEvent && (
        <div className="bg-dark-bg border border-dark-border rounded p-3 mb-4">
          <div className="flex items-center justify-between mb-2">
            <div className="text-white text-sm font-mono">
              {currentEvent.device.ip}
            </div>
            <div className={`text-xs px-2 py-1 rounded ${
              currentEvent.eventType === 'discovered' ? 'bg-blue-900/30 text-blue-400' :
              currentEvent.eventType === 'blockchain_confirmed' ? 'bg-green-900/30 text-green-400' :
              'bg-yellow-900/30 text-yellow-400'
            }`}>
              {currentEvent.eventType.replace('_', ' ')}
            </div>
          </div>
          <div className="text-xs text-gray-400">
            {currentEvent.timestamp.toLocaleString()}
          </div>
        </div>
      )}

      {/* Controls */}
      <div className="flex items-center gap-2">
        <button
          onClick={handleReset}
          className="p-2 hover:bg-dark-bg rounded transition-colors"
          title="Reset"
        >
          <RotateCcw size={18} className="text-gray-400" />
        </button>
        {isPlaying ? (
          <button
            onClick={handlePause}
            className="p-2 hover:bg-dark-bg rounded transition-colors"
            title="Pause"
          >
            <Pause size={18} className="text-white" />
          </button>
        ) : (
          <button
            onClick={handlePlay}
            className="p-2 hover:bg-dark-bg rounded transition-colors"
            title="Play"
          >
            <Play size={18} className="text-white" />
          </button>
        )}
        <button
          onClick={handleSkip}
          disabled={currentEventIndex >= events.length - 1}
          className="p-2 hover:bg-dark-bg rounded transition-colors disabled:opacity-50"
          title="Skip Next"
        >
          <SkipForward size={18} className="text-gray-400" />
        </button>
        <div className="flex-1" />
        <div className="text-xs text-gray-400">
          Speed: {speed}x
        </div>
      </div>
    </div>
  );
}
