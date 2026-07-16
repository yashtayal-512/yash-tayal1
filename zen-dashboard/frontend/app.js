// Client Logic - Zen Productivity Dashboard

// API Endpoints
const API_TASKS = '/api/tasks';
const API_NOTES = '/api/notes';

// State Variables
let timerInterval = null;
let timerTimeLeft = 1500; // 25 mins in seconds
let timerTotalDuration = 1500;
let timerIsRunning = false;

// DOM Elements
const digitalClock = document.getElementById('digital-clock');
const dashboardDate = document.getElementById('dashboard-date');
const greetingTitle = document.getElementById('greeting-title');

// Timer DOM Elements
const timerTimeDisplay = document.getElementById('timer-time');
const timerPlayBtn = document.getElementById('timer-play-btn');
const timerResetBtn = document.getElementById('timer-reset-btn');
const timerProgressRing = document.getElementById('timer-progress-ring');
const modeButtons = document.querySelectorAll('.mode-btn');
const timerAlertAudio = document.getElementById('audio-timer-alert');

// Tasks DOM Elements
const taskListItems = document.getElementById('task-list-items');
const newTaskForm = document.getElementById('new-task-form');
const taskInput = document.getElementById('task-input');
const taskCountBadge = document.getElementById('task-count-badge');

// Notes DOM Elements
const notesTextarea = document.getElementById('notes-textarea');
const notesStatusIndicator = document.getElementById('notes-status-indicator');

// Audio DOM Elements
const audioTracks = {
    rain: {
        audio: document.getElementById('audio-rain'),
        btn: document.getElementById('btn-play-rain'),
        slider: document.getElementById('slider-rain'),
        container: document.getElementById('track-rain')
    },
    forest: {
        audio: document.getElementById('audio-forest'),
        btn: document.getElementById('btn-play-forest'),
        slider: document.getElementById('slider-forest'),
        container: document.getElementById('track-forest')
    },
    waves: {
        audio: document.getElementById('audio-waves'),
        btn: document.getElementById('btn-play-waves'),
        slider: document.getElementById('slider-waves'),
        container: document.getElementById('track-waves')
    }
};

// ==========================================
// 1. Initializer & Clock Widget
// ==========================================
function init() {
    updateClock();
    setInterval(updateClock, 1000);
    
    initTimer();
    initTasks();
    initNotes();
    initAudio();
}

function updateClock() {
    const now = new Date();
    
    // Update digital clock
    const hours = String(now.getHours()).padStart(2, '0');
    const minutes = String(now.getMinutes()).padStart(2, '0');
    const seconds = String(now.getSeconds()).padStart(2, '0');
    digitalClock.textContent = `${hours}:${minutes}:${seconds}`;
    
    // Update date representation
    const options = { weekday: 'long', year: 'numeric', month: 'long', day: 'numeric' };
    dashboardDate.textContent = now.toLocaleDateString('en-US', options);
    
    // Dynamic greeting based on hour
    const hour = now.getHours();
    let greet = 'Good morning';
    if (hour >= 12 && hour < 17) {
        greet = 'Good afternoon';
    } else if (hour >= 17 && hour < 22) {
        greet = 'Good evening';
    } else if (hour >= 22 || hour < 5) {
        greet = 'Good night';
    }
    greetingTitle.textContent = `${greet}, Mindful Creator`;
}

// ==========================================
// 2. Pomodoro Focus Timer
// ==========================================
const CIRCUMFERENCE = 2 * Math.PI * 98; // radius = 98 -> ~615.75

function initTimer() {
    timerProgressRing.style.strokeDasharray = `${CIRCUMFERENCE} ${CIRCUMFERENCE}`;
    setProgress(1);

    // Mode Buttons Listeners
    modeButtons.forEach(btn => {
        btn.addEventListener('click', () => {
            modeButtons.forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
            
            const duration = parseInt(btn.getAttribute('data-duration'), 10);
            resetTimerWithDuration(duration);
        });
    });

    // Play/Pause Listener
    timerPlayBtn.addEventListener('click', () => {
        if (timerIsRunning) {
            pauseTimer();
        } else {
            startTimer();
        }
    });

    // Reset Listener
    timerResetBtn.addEventListener('click', () => {
        const activeBtn = document.querySelector('.mode-btn.active');
        const duration = parseInt(activeBtn.getAttribute('data-duration'), 10);
        resetTimerWithDuration(duration);
    });
}

function setProgress(fraction) {
    const offset = CIRCUMFERENCE - (fraction * CIRCUMFERENCE);
    timerProgressRing.style.strokeDashoffset = offset;
}

function updateTimerDisplay() {
    const mins = Math.floor(timerTimeLeft / 60);
    const secs = timerTimeLeft % 60;
    timerTimeDisplay.textContent = `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

function startTimer() {
    if (timerIsRunning) return;
    
    timerIsRunning = true;
    timerPlayBtn.textContent = 'Pause';
    timerPlayBtn.classList.remove('btn-primary');
    timerPlayBtn.classList.add('btn-secondary');
    
    timerInterval = setInterval(() => {
        if (timerTimeLeft > 0) {
            timerTimeLeft--;
            updateTimerDisplay();
            setProgress(timerTimeLeft / timerTotalDuration);
        } else {
            // Timer complete
            handleTimerComplete();
        }
    }, 1000);
}

function pauseTimer() {
    if (!timerIsRunning) return;
    
    timerIsRunning = false;
    timerPlayBtn.textContent = 'Start';
    timerPlayBtn.classList.remove('btn-secondary');
    timerPlayBtn.classList.add('btn-primary');
    
    clearInterval(timerInterval);
}

function resetTimerWithDuration(seconds) {
    pauseTimer();
    timerTotalDuration = seconds;
    timerTimeLeft = seconds;
    updateTimerDisplay();
    setProgress(1);
}

function handleTimerComplete() {
    pauseTimer();
    timerAlertAudio.play().catch(e => console.log('Audio playback block:', e));
    
    // Flash screen alert or message
    alert('Focus session complete! Time to take a mindful breath.');
    
    // Automatically switch to break mode if we completed focus, or back to focus
    const activeBtn = document.querySelector('.mode-btn.active');
    if (activeBtn.id === 'mode-work') {
        document.getElementById('mode-short').click();
    } else {
        document.getElementById('mode-work').click();
    }
}

// ==========================================
// 3. Zen Tasks Board API Communication
// ==========================================
function initTasks() {
    fetchTasks();

    newTaskForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        const title = taskInput.value.trim();
        if (!title) return;

        try {
            const response = await fetch(API_TASKS, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ title })
            });

            if (response.ok) {
                taskInput.value = '';
                fetchTasks();
            }
        } catch (err) {
            console.error('Error creating task:', err);
        }
    });
}

async function fetchTasks() {
    try {
        const response = await fetch(API_TASKS);
        if (!response.ok) throw new Error('Network error loading tasks');
        const tasks = await response.json();
        renderTasks(tasks);
    } catch (err) {
        console.error('Error fetching tasks:', err);
    }
}

function renderTasks(tasks) {
    taskListItems.innerHTML = '';
    let activeCount = 0;

    tasks.forEach(task => {
        if (!task.completed) activeCount++;
        
        const li = document.createElement('li');
        li.className = `task-item ${task.completed ? 'completed' : ''}`;
        
        li.innerHTML = `
            <div class="task-item-left" id="task-left-${task.id}">
                <div class="checkbox-custom"></div>
                <span class="task-title-text">${escapeHtml(task.title)}</span>
            </div>
            <button class="delete-task-btn" id="delete-btn-${task.id}">&times;</button>
        `;

        // Click handler to toggle status
        li.querySelector('.task-item-left').addEventListener('click', () => {
            toggleTask(task.id);
        });

        // Click handler to delete task
        li.querySelector('.delete-task-btn').addEventListener('click', (e) => {
            e.stopPropagation();
            deleteTask(task.id);
        });

        taskListItems.appendChild(li);
    });

    taskCountBadge.textContent = `${activeCount} Active`;
}

async function toggleTask(id) {
    try {
        const response = await fetch(`${API_TASKS}?id=${id}`, {
            method: 'PUT'
        });
        if (response.ok) {
            fetchTasks();
        }
    } catch (err) {
        console.error('Error toggling task:', err);
    }
}

async function deleteTask(id) {
    try {
        const response = await fetch(`${API_TASKS}?id=${id}`, {
            method: 'DELETE'
        });
        if (response.ok) {
            fetchTasks();
        }
    } catch (err) {
        console.error('Error deleting task:', err);
    }
}

function escapeHtml(str) {
    return str
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}

// ==========================================
// 4. Notes Autosaving & Debouncing
// ==========================================
let noteSaveTimeout = null;

function initNotes() {
    loadNotes();

    notesTextarea.addEventListener('input', () => {
        setNotesStatus('Saving changes...', 'saving');
        
        // Debounce network write (waits 800ms after user stops typing)
        clearTimeout(noteSaveTimeout);
        noteSaveTimeout = setTimeout(saveNotes, 800);
    });
}

async function loadNotes() {
    try {
        const response = await fetch(API_NOTES);
        if (response.ok) {
            const data = await response.json();
            notesTextarea.value = data.content || '';
            setNotesStatus('All changes saved', 'saved');
        }
    } catch (err) {
        console.error('Error loading notes:', err);
        setNotesStatus('Offline mode', 'saving');
    }
}

async function saveNotes() {
    const content = notesTextarea.value;
    try {
        const response = await fetch(API_NOTES, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ content })
        });
        if (response.ok) {
            setNotesStatus('All changes saved', 'saved');
        } else {
            setNotesStatus('Save failed', 'saving');
        }
    } catch (err) {
        console.error('Error saving notes:', err);
        setNotesStatus('Save failed (Offline)', 'saving');
    }
}

function setNotesStatus(text, state) {
    notesStatusIndicator.textContent = text;
    if (state === 'saving') {
        notesStatusIndicator.classList.add('saving');
    } else {
        notesStatusIndicator.classList.remove('saving');
    }
}

// ==========================================
// 5. Ambient Audio Controllers
// ==========================================
function initAudio() {
    Object.keys(audioTracks).forEach(key => {
        const track = audioTracks[key];
        
        // Volume Change listener
        track.slider.addEventListener('input', (e) => {
            track.audio.volume = e.target.value;
        });

        // Trigger track play/pause toggle
        track.btn.addEventListener('click', () => {
            toggleAudio(key);
        });
    });
}

function toggleAudio(key) {
    const track = audioTracks[key];
    const isPlaying = track.container.classList.contains('playing');
    
    if (isPlaying) {
        // Pause sound
        track.audio.pause();
        track.container.classList.remove('playing');
        track.btn.textContent = '▶';
    } else {
        // Play sound
        track.audio.volume = track.slider.value;
        track.audio.play().then(() => {
            track.container.classList.add('playing');
            track.btn.textContent = '⏸';
        }).catch(err => {
            console.warn(`Could not autoplay audio track: ${key}`, err);
            alert(`Unable to stream ambient track. Please ensure you allow audio playback in your browser settings.`);
        });
    }
}

// Kickstart dashboard operations
document.addEventListener('DOMContentLoaded', init);
