import {afterEach,describe,expect,it} from 'vitest';
import {cleanup,render,screen} from '@testing-library/react';
import App from './App';

afterEach(()=>{cleanup();localStorage.clear()});
describe('SmartQueue dashboard',()=>{
  it('shows a disconnected empty state until an operator supplies a JWT',()=>{
    render(<App/>);
    expect(screen.getByText('Disconnected')).toBeInTheDocument();
    expect(screen.getByText(/Enter a signed admin JWT/)).toBeInTheDocument();
    expect(screen.getByText('Collecting live samples')).toBeInTheDocument();
    expect(screen.getByText('Development traffic simulation')).toBeInTheDocument();
  });
});
